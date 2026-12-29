package ua.corvus.dock.feature.appearance

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ua.corvus.dock.R
import ua.corvus.dock.core.LocalLog
import ua.corvus.dock.settings.AppearanceSettings
import ua.corvus.dock.settings.DockSettings
import ua.corvus.dock.settings.DockSettingsRepository
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind

private enum class ColorTarget { PRIMARY, ACCENT }

@Composable
fun AppearanceSettingsContent() {
    val context = LocalContext.current
    val repository = remember(context) {
        DockSettingsRepository.get(context.applicationContext)
    }
    val settings by repository.settings.collectAsState(initial = DockSettings())
    val scope = rememberCoroutineScope()
    val appearance = AppearanceModel.normalize(settings.appearance)

    val update: ((AppearanceSettings) -> AppearanceSettings) -> Unit = { transform ->
        scope.launch {
            try {
                repository.updateAppearance { current ->
                    AppearanceModel.normalize(transform(current))
                }
            } catch (throwable: Throwable) {
                LocalLog.error(AppearanceModel.FEATURE_ID, "updateAppearance", throwable)
            }
        }
    }

    var customImageError by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            customImageError = false
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            update { current ->
                current.copy(
                    emblem = EmblemKind.CUSTOM_IMAGE,
                    customEmblemUri = uri.toString(),
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SectionTitle(stringResource(R.string.appearance_skin_title))
        for (rowSkins in SkinCatalog.all.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (skin in rowSkins) {
                    val selected = appearance.skinId == skin.id
                    ChoiceButton(
                        text = stringResource(skin.nameRes),
                        selected = selected,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            update { current -> AppearanceModel.forSkin(current, skin.id) }
                        },
                    )
                }
                if (rowSkins.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        SectionTitle(stringResource(R.string.appearance_colors_title))
        ColorEditor(
            appearance = appearance,
            onApplyColor = { target, color, addRecent ->
                update { current ->
                    val recolored = when (target) {
                        ColorTarget.PRIMARY -> current.copy(primaryColor = color)
                        ColorTarget.ACCENT -> current.copy(accentColor = color)
                    }
                    if (addRecent) {
                        AppearanceModel.withRecentColor(recolored, color)
                    } else {
                        recolored
                    }
                }
            },
            onAddRecent = { color ->
                update { current -> AppearanceModel.withRecentColor(current, color) }
            },
        )

        LabeledSlider(
            label = stringResource(R.string.appearance_opacity),
            value = appearance.opacity,
            range = AppearanceModel.MIN_OPACITY..1f,
            valueText = stringResource(
                R.string.appearance_value_percent,
                (appearance.opacity * 100f).toInt(),
            ),
            defaultText = stringResource(R.string.appearance_value_percent, 100),
            onChange = { value -> update { current -> current.copy(opacity = value) } },
            onDefault = { update { current -> current.copy(opacity = 1f) } },
        )

        SectionTitle(stringResource(R.string.appearance_shape_title))
        for (rowShapes in DockShape.entries.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (shape in rowShapes) {
                    ChoiceButton(
                        text = stringResource(shapeLabelRes(shape)),
                        selected = appearance.shape == shape,
                        modifier = Modifier.weight(1f),
                        onClick = { update { current -> current.copy(shape = shape) } },
                    )
                }
                if (rowShapes.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        SectionTitle(stringResource(R.string.appearance_volume_title))
        LabeledSlider(
            label = stringResource(R.string.appearance_bevel),
            value = appearance.bevel,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.bevel * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(bevel = value) } },
            onDefault = { update { current -> current.copy(bevel = 0.5f) } },
        )
        LabeledSlider(
            label = stringResource(R.string.appearance_depth),
            value = appearance.depth,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.depth * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(depth = value) } },
            onDefault = { update { current -> current.copy(depth = 0.5f) } },
        )

        SectionTitle(stringResource(R.string.appearance_shadow_title))
        LabeledSlider(
            label = stringResource(R.string.appearance_shadow_radius),
            value = appearance.shadowRadius,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.shadowRadius * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(shadowRadius = value) } },
            onDefault = { update { current -> current.copy(shadowRadius = 0.5f) } },
        )
        LabeledSlider(
            label = stringResource(R.string.appearance_shadow_offset),
            value = appearance.shadowOffset,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.shadowOffset * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(shadowOffset = value) } },
            onDefault = { update { current -> current.copy(shadowOffset = 0.5f) } },
        )
        LabeledSlider(
            label = stringResource(R.string.appearance_shadow_strength),
            value = appearance.shadowStrength,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.shadowStrength * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(shadowStrength = value) } },
            onDefault = { update { current -> current.copy(shadowStrength = 0.5f) } },
        )
        LabeledSlider(
            label = stringResource(R.string.appearance_highlight),
            value = appearance.highlight,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.highlight * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(highlight = value) } },
            onDefault = { update { current -> current.copy(highlight = 0.5f) } },
        )

        SectionTitle(stringResource(R.string.appearance_emblem_title))
        for (rowEmblems in EmblemKind.entries.chunked(2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (emblem in rowEmblems) {
                    ChoiceButton(
                        text = stringResource(emblemLabelRes(emblem)),
                        selected = appearance.emblem == emblem,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (emblem == EmblemKind.CUSTOM_IMAGE) {
                                if (appearance.customEmblemUri != null) {
                                    update { current -> current.copy(emblem = emblem) }
                                } else {
                                    try {
                                        customImageError = false
                                        picker.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                                            ),
                                        )
                                    } catch (throwable: Throwable) {
                                        customImageError = true
                                        LocalLog.error(
                                            AppearanceModel.FEATURE_ID,
                                            "pickImage",
                                            throwable,
                                        )
                                    }
                                }
                            } else {
                                update { current -> current.copy(emblem = emblem) }
                            }
                        },
                    )
                }
                if (rowEmblems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        if (appearance.emblem == EmblemKind.CUSTOM_IMAGE) {
            OutlinedButton(
                onClick = {
                    try {
                        customImageError = false
                        picker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly,
                            ),
                        )
                    } catch (throwable: Throwable) {
                        customImageError = true
                        LocalLog.error(AppearanceModel.FEATURE_ID, "pickImage", throwable)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.appearance_pick_image))
            }
            Text(
                text = stringResource(R.string.appearance_custom_image_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (customImageError) {
            Text(
                text = stringResource(R.string.appearance_pick_image_failed),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        LabeledSlider(
            label = stringResource(R.string.appearance_emblem_size),
            value = appearance.emblemSize,
            range = 0f..1f,
            valueText = stringResource(R.string.appearance_value_percent, (appearance.emblemSize * 100f).toInt()),
            defaultText = stringResource(R.string.appearance_value_percent, 50),
            onChange = { value -> update { current -> current.copy(emblemSize = value) } },
            onDefault = { update { current -> current.copy(emblemSize = 0.5f) } },
        )
        ColorRow(
            label = stringResource(R.string.appearance_emblem_color),
            color = appearance.emblemColor,
            recentColors = appearance.recentColors,
            onPickColor = { color ->
                update { current ->
                    AppearanceModel.withRecentColor(current.copy(emblemColor = color), color)
                }
            },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.appearance_material_you),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.appearance_material_you_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = appearance.useMaterialYou,
                onCheckedChange = { checked ->
                    update { current -> current.copy(useMaterialYou = checked) }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }

        OutlinedButton(
            onClick = {
                update { current ->
                    AppearanceModel.defaults().copy(diameterDp = current.diameterDp)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(stringResource(R.string.appearance_reset))
        }
    }
}

@Composable
private fun ColorEditor(
    appearance: AppearanceSettings,
    onApplyColor: (ColorTarget, Int, Boolean) -> Unit,
    onAddRecent: (Int) -> Unit,
) {
    var target by remember { mutableStateOf(ColorTarget.PRIMARY) }
    val selectedColor = if (target == ColorTarget.PRIMARY) {
        appearance.primaryColor
    } else {
        appearance.accentColor
    }
    val skinDefault = SkinCatalog.forId(appearance.skinId)
    val defaultSelectedColor = if (target == ColorTarget.PRIMARY) {
        skinDefault.primaryColor
    } else {
        skinDefault.accentColor
    }
    val defaultHsv = ColorMath.rgbToHsv(defaultSelectedColor)
    val hsv = ColorMath.rgbToHsv(selectedColor)
    var latestColor by remember { mutableStateOf(selectedColor) }
    var hexInput by remember { mutableStateOf(ColorMath.toHex(selectedColor)) }
    var hexError by remember { mutableStateOf(false) }

    LaunchedEffect(target, selectedColor) {
        latestColor = selectedColor
        hexInput = ColorMath.toHex(selectedColor)
        hexError = false
    }

    fun applyColor(color: Int, addRecent: Boolean = true) {
        val opaque = ColorMath.opaque(color)
        latestColor = opaque
        onApplyColor(target, opaque, addRecent)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChoiceButton(
            text = stringResource(R.string.appearance_color_target_primary),
            selected = target == ColorTarget.PRIMARY,
            modifier = Modifier.weight(1f),
            onClick = { target = ColorTarget.PRIMARY },
        )
        ChoiceButton(
            text = stringResource(R.string.appearance_color_target_accent),
            selected = target == ColorTarget.ACCENT,
            modifier = Modifier.weight(1f),
            onClick = { target = ColorTarget.ACCENT },
        )
    }

    ColorRow(
        label = stringResource(
            if (target == ColorTarget.PRIMARY) {
                R.string.appearance_primary_color
            } else {
                R.string.appearance_accent_color
            },
        ),
        color = selectedColor,
        recentColors = appearance.recentColors,
        onPickColor = { color -> applyColor(color) },
    )

    LabeledSlider(
        label = stringResource(R.string.appearance_hue),
        value = hsv.hue,
        range = 0f..360f,
        valueText = stringResource(R.string.appearance_value_degrees, hsv.hue.toInt()),
        defaultText = stringResource(
            R.string.appearance_value_degrees,
            defaultHsv.hue.toInt(),
        ),
        onChange = { hue ->
            applyColor(
                ColorMath.hsvToColor(hue, hsv.saturation, hsv.value),
                addRecent = false,
            )
        },
        onFinished = { onAddRecent(latestColor) },
        onDefault = {
            applyColor(ColorMath.hsvToColor(defaultHsv.hue, hsv.saturation, hsv.value))
        },
    )
    LabeledSlider(
        label = stringResource(R.string.appearance_saturation),
        value = hsv.saturation,
        range = 0f..1f,
        valueText = stringResource(R.string.appearance_value_percent, (hsv.saturation * 100f).toInt()),
        defaultText = stringResource(
            R.string.appearance_value_percent,
            (defaultHsv.saturation * 100f).toInt(),
        ),
        onChange = { saturation ->
            applyColor(
                ColorMath.hsvToColor(hsv.hue, saturation, hsv.value),
                addRecent = false,
            )
        },
        onFinished = { onAddRecent(latestColor) },
        onDefault = {
            applyColor(ColorMath.hsvToColor(hsv.hue, defaultHsv.saturation, hsv.value))
        },
    )
    LabeledSlider(
        label = stringResource(R.string.appearance_value),
        value = hsv.value,
        range = 0f..1f,
        valueText = stringResource(R.string.appearance_value_percent, (hsv.value * 100f).toInt()),
        defaultText = stringResource(
            R.string.appearance_value_percent,
            (defaultHsv.value * 100f).toInt(),
        ),
        onChange = { value ->
            applyColor(
                ColorMath.hsvToColor(hsv.hue, hsv.saturation, value),
                addRecent = false,
            )
        },
        onFinished = { onAddRecent(latestColor) },
        onDefault = {
            applyColor(ColorMath.hsvToColor(hsv.hue, hsv.saturation, defaultHsv.value))
        },
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = hexInput,
            onValueChange = { hexInput = it },
            label = { Text(stringResource(R.string.appearance_hex_label)) },
            singleLine = true,
            isError = hexError,
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = {
                val parsed = ColorMath.parseHex(hexInput)
                if (parsed == null) {
                    hexError = true
                } else {
                    hexError = false
                    applyColor(parsed)
                }
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.appearance_apply_hex))
        }
    }
    if (hexError) {
        Text(
            text = stringResource(R.string.appearance_hex_invalid),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun ColorRow(
    label: String,
    color: Int,
    recentColors: List<Int>,
    onPickColor: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(color))
                    .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
            )
            Text(
                text = ColorMath.toHex(color),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (recentColors.isNotEmpty()) {
            Text(
                text = stringResource(R.string.appearance_recent_colors),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (recent in recentColors.take(8)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onPickColor(recent) }
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(Color(recent))
                            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    defaultText: String,
    onChange: (Float) -> Unit,
    onFinished: () -> Unit = {},
    onDefault: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            onValueChangeFinished = onFinished,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                onClick = onDefault,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.appearance_default_action, defaultText),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun ChoiceButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            contentPadding = ButtonDefaults.ContentPadding,
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp),
            contentPadding = ButtonDefaults.ContentPadding,
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun shapeLabelRes(shape: DockShape): Int {
    return when (shape) {
        DockShape.CIRCLE -> R.string.shape_circle
        DockShape.SQUIRCLE -> R.string.shape_squircle
        DockShape.HEXAGON -> R.string.shape_hexagon
        DockShape.CAPSULE -> R.string.shape_capsule
    }
}

private fun emblemLabelRes(emblem: EmblemKind): Int {
    return when (emblem) {
        EmblemKind.DOT -> R.string.emblem_dot
        EmblemKind.RING -> R.string.emblem_ring
        EmblemKind.CROW -> R.string.emblem_crow
        EmblemKind.NONE -> R.string.emblem_none
        EmblemKind.CUSTOM_IMAGE -> R.string.emblem_custom_image
    }
}
