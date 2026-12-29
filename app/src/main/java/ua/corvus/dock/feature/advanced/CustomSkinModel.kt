package ua.corvus.dock.feature.advanced

import java.util.Locale
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind
import ua.corvus.dock.settings.SkinExport
import ua.corvus.dock.settings.SkinSpec

enum class LayerRole(val id: String) {
    SHADOW("shadow"),
    BODY("body"),
    BEVEL("bevel"),
    INNER("inner"),
    HIGHLIGHT("highlight"),
    EMBLEM("emblem"),
    ;

    companion object {
        fun fromId(rawId: String?): LayerRole? = entries.firstOrNull { it.id == rawId }
    }
}

data class SkinLayer(
    val role: LayerRole = LayerRole.BODY,
    val color: Int = CustomSkinModel.DEFAULT_LAYER_COLOR,
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val enabled: Boolean = true,
)

data class CustomSkin(
    val id: String,
    val name: String,
    val shape: DockShape = DockShape.CIRCLE,
    val emblem: EmblemKind = EmblemKind.DOT,
    val layers: List<SkinLayer> = emptyList(),
)

object CustomSkinModel {
    const val MIN_LAYERS = 1
    const val MAX_LAYERS = 8
    const val MAX_NAME_LENGTH = 40
    const val DEFAULT_LAYER_COLOR = 0xFF0E1016.toInt()
    const val MIN_LAYER_SCALE = 0.1f
    const val MAX_LAYER_SCALE = 1.2f

    fun defaultLayers(): List<SkinLayer> {
        return listOf(
            SkinLayer(
                role = LayerRole.SHADOW,
                color = 0xFF000000.toInt(),
                alpha = 0.35f,
                scale = 1.04f,
            ),
            SkinLayer(
                role = LayerRole.BODY,
                color = 0xFF0E1016.toInt(),
                alpha = 1f,
                scale = 1f,
            ),
            SkinLayer(
                role = LayerRole.BEVEL,
                color = 0xFF3B4A8C.toInt(),
                alpha = 0.65f,
                scale = 0.96f,
            ),
            SkinLayer(
                role = LayerRole.INNER,
                color = 0xFF07080C.toInt(),
                alpha = 0.85f,
                scale = 0.72f,
            ),
            SkinLayer(
                role = LayerRole.EMBLEM,
                color = 0xFFE9EAF2.toInt(),
                alpha = 1f,
                scale = 0.22f,
            ),
        )
    }

    fun parseColorHex(raw: String?): Int? {
        val cleaned = raw?.trim()?.removePrefix("#") ?: return null
        if (cleaned.length != 6 && cleaned.length != 8) return null
        if (cleaned.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        return if (cleaned.length == 6) {
            (0xFF000000L or parsed).toInt()
        } else {
            parsed.toInt()
        }
    }

    fun colorHex(color: Int): String {
        return "#" + String.format(Locale.ROOT, "%06X", color and 0xFFFFFF)
    }

    fun normalizeId(raw: String?): String {
        val cleaned = raw.orEmpty()
            .trim()
            .lowercase(Locale.ROOT)
            .map { ch -> if (ch in 'a'..'z' || ch in '0'..'9' || ch == '_') ch else '_' }
            .joinToString("")
            .trim('_')
            .take(MAX_NAME_LENGTH)
        return cleaned.ifEmpty { "custom" }
    }

    fun uniqueId(existing: Collection<String>, base: String = "custom"): String {
        val baseId = normalizeId(base)
        val taken = existing.map { normalizeId(it) }.toSet()
        if (baseId !in taken) return baseId
        var index = 2
        while (true) {
            val suffix = "_$index"
            val candidate = (baseId.take(MAX_NAME_LENGTH - suffix.length) + suffix)
                .trim('_')
                .ifEmpty { "custom$suffix" }
            if (candidate !in taken) return candidate
            index++
        }
    }

    fun normalizeLayer(layer: SkinLayer): SkinLayer {
        val alpha = if (layer.alpha.isFinite()) layer.alpha.coerceIn(0f, 1f) else 1f
        val scale = if (layer.scale.isFinite()) {
            layer.scale.coerceIn(MIN_LAYER_SCALE, MAX_LAYER_SCALE)
        } else {
            1f
        }
        return layer.copy(alpha = alpha, scale = scale)
    }

    fun normalize(skin: CustomSkin): CustomSkin {
        val id = normalizeId(skin.id)
        val name = skin.name.trim().take(MAX_NAME_LENGTH).ifEmpty { id }
        val layers = skin.layers
            .map(::normalizeLayer)
            .ifEmpty { defaultLayers() }
            .take(MAX_LAYERS)
        return skin.copy(id = id, name = name, layers = layers)
    }

    fun normalizeList(skins: List<CustomSkin>): List<CustomSkin> {
        val result = LinkedHashMap<String, CustomSkin>()
        for (skin in skins) {
            val normalized = normalize(skin)
            if (normalized.id !in result) result[normalized.id] = normalized
        }
        return result.values.toList()
    }

    fun newSkin(index: Int, name: String = "custom_$index"): CustomSkin {
        return normalize(
            CustomSkin(
                id = "custom_$index",
                name = name,
                layers = defaultLayers(),
            ),
        )
    }

    fun addLayer(
        skin: CustomSkin,
        role: LayerRole = LayerRole.BODY,
        color: Int = DEFAULT_LAYER_COLOR,
    ): CustomSkin {
        val normalized = normalize(skin)
        if (normalized.layers.size >= MAX_LAYERS) return normalized
        return normalized.copy(
            layers = normalized.layers + normalizeLayer(SkinLayer(role = role, color = color)),
        )
    }

    fun removeLayer(skin: CustomSkin, index: Int): CustomSkin {
        val normalized = normalize(skin)
        if (normalized.layers.size <= MIN_LAYERS) return normalized
        if (index !in normalized.layers.indices) return normalized
        return normalized.copy(
            layers = normalized.layers.filterIndexed { layerIndex, _ -> layerIndex != index },
        )
    }

    fun moveLayer(skin: CustomSkin, from: Int, to: Int): CustomSkin {
        val normalized = normalize(skin)
        if (from !in normalized.layers.indices || to !in normalized.layers.indices || from == to) {
            return normalized
        }
        val layers = normalized.layers.toMutableList()
        val moved = layers.removeAt(from)
        layers.add(to, moved)
        return normalized.copy(layers = layers.map(::normalizeLayer))
    }

    fun updateLayer(skin: CustomSkin, index: Int, layer: SkinLayer): CustomSkin {
        val normalized = normalize(skin)
        if (index !in normalized.layers.indices) return normalized
        return normalized.copy(
            layers = normalized.layers.mapIndexed { layerIndex, current ->
                if (layerIndex == index) normalizeLayer(layer) else current
            },
        )
    }

    fun toSkinSpec(skin: CustomSkin): SkinSpec {
        val normalized = normalize(skin)
        val colors = ArrayList<Int>(normalized.layers.size)
        val params = LinkedHashMap<String, Float>()
        normalized.layers.forEachIndexed { index, layer ->
            colors += layer.color
            params["l$index.role"] = layer.role.ordinal.toFloat()
            params["l$index.alpha"] = layer.alpha
            params["l$index.scale"] = layer.scale
            params["l$index.enabled"] = if (layer.enabled) 1f else 0f
        }
        return SkinSpec(
            id = normalized.id,
            name = normalized.name,
            shape = normalized.shape,
            colors = colors,
            emblem = normalized.emblem,
            params = params,
        )
    }

    fun fromSkinSpec(spec: SkinSpec): CustomSkin {
        val maxIndex = spec.params.keys.mapNotNull { key ->
            if (!key.startsWith("l") || !key.contains('.')) return@mapNotNull null
            key.substringAfter('l').substringBefore('.').toIntOrNull()
        }.maxOrNull() ?: -1
        val count = maxOf(spec.colors.size, maxIndex + 1).coerceIn(0, MAX_LAYERS)
        val layers = if (count == 0) {
            defaultLayers()
        } else {
            (0 until count).map { index ->
                val roleOrdinal = spec.params["l$index.role"]
                    ?.takeIf { it.isFinite() }
                    ?.toInt()
                val role = LayerRole.entries.getOrNull(roleOrdinal ?: -1) ?: LayerRole.BODY
                val color = spec.colors.getOrElse(index) { DEFAULT_LAYER_COLOR }
                val alpha = spec.params["l$index.alpha"] ?: 1f
                val scale = spec.params["l$index.scale"] ?: 1f
                val enabled = (spec.params["l$index.enabled"] ?: 1f) >= 0.5f
                normalizeLayer(
                    SkinLayer(
                        role = role,
                        color = color,
                        alpha = alpha,
                        scale = scale,
                        enabled = enabled,
                    ),
                )
            }
        }
        return normalize(
            CustomSkin(
                id = spec.id,
                name = spec.name,
                shape = spec.shape,
                emblem = spec.emblem,
                layers = layers,
            ),
        )
    }

    fun export(skins: List<CustomSkin>): SkinExport {
        return SkinExport(
            schemaVersion = SkinExport.CURRENT_SCHEMA_VERSION,
            skins = normalizeList(skins).map(::toSkinSpec),
        )
    }

    fun import(export: SkinExport): List<CustomSkin> {
        return normalizeList(export.skins.map(::fromSkinSpec))
    }
}
