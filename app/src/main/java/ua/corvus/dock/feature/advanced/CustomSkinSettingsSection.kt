package ua.corvus.dock.feature.advanced

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinExportCodec

private const val SKINS_TAG = "m14-advanced"

private val SKIN_PALETTE = listOf(
    0xFF0E1016.toInt(),
    0xFF171B30.toInt(),
    0xFF3B4A8C.toInt(),
    0xFF6B4E9E.toInt(),
    0xFF8A5FC4.toInt(),
    0xFFE9EAF2.toInt(),
    0xFFE0A030.toInt(),
    0xFF5B6236.toInt(),
)

@Composable
internal fun CustomSkinSettingsSection(
    settings: AdvancedSettings,
    onUpdate: AdvancedUpdate,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editingId by remember { mutableStateOf<String?>(null) }
    var exportPayload by remember { mutableStateOf<String?>(null) }
    val defaultSkinName = stringResource(R.string.advanced_skins_default_name)
    val exportDoneText = stringResource(R.string.advanced_skins_export_done)
    val exportFailedText = stringResource(R.string.advanced_skins_export_failed)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val payload = exportPayload
        exportPayload = null
        if (uri != null && payload != null) {
            scope.launch {
                try {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                        writer.write(payload)
                    }
                    Toast.makeText(
                        context,
                        exportDoneText,
                        Toast.LENGTH_SHORT,
                    ).show()
                } catch (throwable: Throwable) {
                    LocalLog.error(SKINS_TAG, "exportSkins", throwable)
                    Toast.makeText(
                        context,
                        exportFailedText,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (settings.customSkins.isEmpty()) {
            Text(
                text = stringResource(R.string.advanced_skins_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        for (skin in settings.customSkins) {
            val shapeLabel = stringResource(shapeLabelRes(skin.shape))
            val emblemLabel = stringResource(emblemLabelRes(skin.emblem))
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CustomSkinPreview(skin = skin, modifier = Modifier.size(64.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = skin.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "$shapeLabel · $emblemLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val selected = settings.selectedCustomSkinId == skin.id
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = {
                                onUpdate { current ->
                                    current.copy(selectedCustomSkinId = skin.id)
                                }
                            },
                            enabled = !selected,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                stringResource(
                                    if (selected) {
                                        R.string.advanced_skins_selected
                                    } else {
                                        R.string.advanced_skins_select
                                    },
                                ),
                            )
                        }
                        TextButton(
                            onClick = { editingId = skin.id },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_edit))
                        }
                        TextButton(
                            onClick = {
                                onUpdate { current ->
                                    current.copy(
                                        customSkins = current.customSkins.filterNot { it.id == skin.id },
                                        selectedCustomSkinId = current.selectedCustomSkinId
                                            ?.takeIf { it != skin.id },
                                    )
                                }
                                if (editingId == skin.id) editingId = null
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_delete))
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val id = CustomSkinModel.uniqueId(
                        existing = settings.customSkins.map { it.id },
                        base = "custom_${settings.customSkins.size + 1}",
                    )
                    val newSkin = CustomSkinModel.normalize(
                        CustomSkin(
                            id = id,
                            name = defaultSkinName,
                            layers = CustomSkinModel.defaultLayers(),
                        ),
                    )
                    onUpdate { current ->
                        current.copy(customSkins = current.customSkins + newSkin)
                    }
                    editingId = newSkin.id
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.advanced_skins_create))
            }
            OutlinedButton(
                onClick = {
                    exportPayload = SkinExportCodec.encode(
                        CustomSkinModel.export(settings.customSkins),
                    )
                    exportLauncher.launch("corvusdock-skins.json")
                },
                enabled = settings.customSkins.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.advanced_skins_export))
            }
        }

        val currentEdit = editingId?.let { id ->
            settings.customSkins.firstOrNull { it.id == id }
        }
        if (currentEdit != null) {
            var editDraft by remember(currentEdit.id) { mutableStateOf(currentEdit) }
            CustomSkinEditor(
                skin = editDraft,
                onChange = { editDraft = it },
                onSave = {
                    onUpdate { current ->
                        val normalized = CustomSkinModel.normalize(editDraft)
                        current.copy(
                            customSkins = CustomSkinModel.normalizeList(
                                current.customSkins.map { skin ->
                                    if (skin.id == currentEdit.id) normalized else skin
                                },
                            ),
                        )
                    }
                    editingId = null
                },
                onCancel = { editingId = null },
            )
        }
    }
}

@Composable
private fun CustomSkinEditor(
    skin: CustomSkin,
    onChange: (CustomSkin) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.advanced_skins_edit),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CustomSkinPreview(skin = skin, modifier = Modifier.size(96.dp))
            Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = skin.name,
                    onValueChange = { name ->
                        onChange(skin.copy(name = name.take(CustomSkinModel.MAX_NAME_LENGTH)))
                    },
                    label = { Text(stringResource(R.string.advanced_skins_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val shapeLabel = stringResource(shapeLabelRes(skin.shape))
        OutlinedButton(
            onClick = {
                val shapes = DockShape.entries
                val next = shapes[(shapes.indexOf(skin.shape).coerceAtLeast(0) + 1) % shapes.size]
                onChange(skin.copy(shape = next))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.advanced_skins_shape, shapeLabel))
        }
        val emblemLabel = stringResource(emblemLabelRes(skin.emblem))
        OutlinedButton(
            onClick = {
                val emblems = EmblemKind.entries
                val next = emblems[(emblems.indexOf(skin.emblem).coerceAtLeast(0) + 1) % emblems.size]
                onChange(skin.copy(emblem = next))
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.advanced_skins_emblem, emblemLabel))
        }

        for ((index, layer) in skin.layers.withIndex()) {
            val roleLabel = stringResource(layerRoleLabelRes(layer.role))
            val enabledLabel = stringResource(R.string.advanced_skins_layer_enabled)
            val colorLabel = CustomSkinModel.colorHex(layer.color)
            val alphaPercent = (layer.alpha.coerceIn(0f, 1f) * 100f).roundToInt()
            val scalePercent = (
                (layer.scale.coerceIn(CustomSkinModel.MIN_LAYER_SCALE, CustomSkinModel.MAX_LAYER_SCALE) /
                    CustomSkinModel.MAX_LAYER_SCALE) * 100f
                ).roundToInt()
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.advanced_skins_layer, index + 1, roleLabel),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = layer.enabled,
                            onCheckedChange = { enabled ->
                                onChange(
                                    CustomSkinModel.updateLayer(
                                        skin,
                                        index,
                                        layer.copy(enabled = enabled),
                                    ),
                                )
                            },
                            modifier = Modifier.semantics {
                                contentDescription = enabledLabel
                            },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = {
                                onChange(
                                    CustomSkinModel.updateLayer(
                                        skin,
                                        index,
                                        layer.copy(role = nextLayerRole(layer.role)),
                                    ),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_layer_role, roleLabel))
                        }
                        TextButton(
                            onClick = {
                                onChange(
                                    CustomSkinModel.updateLayer(
                                        skin,
                                        index,
                                        layer.copy(color = nextLayerColor(layer.color)),
                                    ),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_layer_color, colorLabel))
                        }
                    }
                    Text(
                        text = stringResource(R.string.advanced_skins_layer_alpha, alphaPercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = layer.alpha.coerceIn(0f, 1f),
                        onValueChange = { alpha ->
                            onChange(
                                CustomSkinModel.updateLayer(skin, index, layer.copy(alpha = alpha)),
                            )
                        },
                        valueRange = 0f..1f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.advanced_skins_layer_scale, scalePercent),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = layer.scale.coerceIn(
                            CustomSkinModel.MIN_LAYER_SCALE,
                            CustomSkinModel.MAX_LAYER_SCALE,
                        ),
                        onValueChange = { scale ->
                            onChange(
                                CustomSkinModel.updateLayer(skin, index, layer.copy(scale = scale)),
                            )
                        },
                        valueRange = CustomSkinModel.MIN_LAYER_SCALE..CustomSkinModel.MAX_LAYER_SCALE,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = {
                                if (index > 0) {
                                    onChange(CustomSkinModel.moveLayer(skin, index, index - 1))
                                }
                            },
                            enabled = index > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_layer_up))
                        }
                        TextButton(
                            onClick = {
                                if (index < skin.layers.lastIndex) {
                                    onChange(CustomSkinModel.moveLayer(skin, index, index + 1))
                                }
                            },
                            enabled = index < skin.layers.lastIndex,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_layer_down))
                        }
                        TextButton(
                            onClick = {
                                onChange(CustomSkinModel.removeLayer(skin, index))
                            },
                            enabled = skin.layers.size > CustomSkinModel.MIN_LAYERS,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.advanced_skins_layer_remove))
                        }
                    }
                }
            }
        }
        if (skin.layers.size < CustomSkinModel.MAX_LAYERS) {
            OutlinedButton(
                onClick = {
                    onChange(CustomSkinModel.addLayer(skin, LayerRole.BODY))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.advanced_skins_add_layer))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSave,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.advanced_skins_save))
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.advanced_dialog_cancel))
            }
        }
    }
}

@Composable
internal fun CustomSkinPreview(
    skin: CustomSkin,
    modifier: Modifier = Modifier,
) {
    val normalized = remember(skin) { CustomSkinModel.normalize(skin) }
    val description = stringResource(R.string.advanced_skins_preview_desc)
    Canvas(modifier = modifier.semantics { contentDescription = description }) {
        val baseRadius = minOf(size.width, size.height) * 0.38f
        val cx = size.width / 2f
        val cy = size.height / 2f
        for (layer in normalized.layers) {
            if (!layer.enabled) continue
            val layerRadius = baseRadius * layer.scale
            val path = buildShapePath(normalized.shape, cx, cy, layerRadius)
            val color = Color(layer.color)
            when (layer.role) {
                LayerRole.SHADOW -> {
                    drawPath(
                        path = path,
                        color = Color.Black.copy(alpha = (layer.alpha * 0.55f).coerceIn(0f, 1f)),
                    )
                }

                LayerRole.BODY -> {
                    drawPath(path = path, color = color.copy(alpha = layer.alpha))
                }

                LayerRole.BEVEL -> {
                    drawPath(
                        path = path,
                        color = color.copy(alpha = layer.alpha),
                        style = Stroke(width = (baseRadius * 0.08f).coerceAtLeast(2f)),
                    )
                }

                LayerRole.INNER -> {
                    drawPath(path = path, color = color.copy(alpha = layer.alpha))
                }

                LayerRole.HIGHLIGHT -> {
                    drawCircle(
                        color = color.copy(alpha = layer.alpha),
                        radius = baseRadius * 0.18f * layer.scale,
                        center = Offset(cx - baseRadius * 0.28f, cy - baseRadius * 0.28f),
                    )
                }

                LayerRole.EMBLEM -> {
                    drawPath(path = path, color = color.copy(alpha = layer.alpha))
                }
            }
        }
    }
}

private fun buildShapePath(
    shape: DockShape,
    cx: Float,
    cy: Float,
    radius: Float,
): Path {
    val path = Path()
    when (shape) {
        DockShape.CIRCLE -> {
            path.addOval(Rect(cx - radius, cy - radius, cx + radius, cy + radius))
        }

        DockShape.SQUIRCLE -> {
            val corner = radius * 0.55f
            val cornerRadius = CornerRadius(corner, corner)
            path.addRoundRect(
                RoundRect(
                    cx - radius,
                    cy - radius,
                    cx + radius,
                    cy + radius,
                    cornerRadius,
                    cornerRadius,
                    cornerRadius,
                    cornerRadius,
                ),
            )
        }

        DockShape.HEXAGON -> {
            for (index in 0 until 6) {
                val angle = Math.toRadians((-90 + index * 60).toDouble())
                val x = cx + radius * cos(angle).toFloat()
                val y = cy + radius * sin(angle).toFloat()
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }

        DockShape.CAPSULE -> {
            val halfHeight = radius * 0.72f
            val corner = halfHeight
            val cornerRadius = CornerRadius(corner, corner)
            path.addRoundRect(
                RoundRect(
                    cx - radius,
                    cy - halfHeight,
                    cx + radius,
                    cy + halfHeight,
                    cornerRadius,
                    cornerRadius,
                    cornerRadius,
                    cornerRadius,
                ),
            )
        }
    }
    return path
}

private fun nextLayerRole(role: LayerRole): LayerRole {
    val roles = LayerRole.entries
    return roles[(roles.indexOf(role).coerceAtLeast(0) + 1) % roles.size]
}

private fun nextLayerColor(color: Int): Int {
    val index = SKIN_PALETTE.indexOf(color)
    if (index < 0) return SKIN_PALETTE[0]
    return SKIN_PALETTE[(index + 1) % SKIN_PALETTE.size]
}

internal fun shapeLabelRes(shape: DockShape): Int = when (shape) {
    DockShape.CIRCLE -> R.string.advanced_shape_circle
    DockShape.SQUIRCLE -> R.string.advanced_shape_squircle
    DockShape.HEXAGON -> R.string.advanced_shape_hexagon
    DockShape.CAPSULE -> R.string.advanced_shape_capsule
}

internal fun emblemLabelRes(emblem: EmblemKind): Int = when (emblem) {
    EmblemKind.DOT -> R.string.advanced_emblem_dot
    EmblemKind.RING -> R.string.advanced_emblem_ring
    EmblemKind.CROW -> R.string.advanced_emblem_crow
    EmblemKind.NONE -> R.string.advanced_emblem_none
    EmblemKind.CUSTOM_IMAGE -> R.string.advanced_emblem_custom
}

internal fun layerRoleLabelRes(role: LayerRole): Int = when (role) {
    LayerRole.SHADOW -> R.string.advanced_layer_shadow
    LayerRole.BODY -> R.string.advanced_layer_body
    LayerRole.BEVEL -> R.string.advanced_layer_bevel
    LayerRole.INNER -> R.string.advanced_layer_inner
    LayerRole.HIGHLIGHT -> R.string.advanced_layer_highlight
    LayerRole.EMBLEM -> R.string.advanced_layer_emblem
}
