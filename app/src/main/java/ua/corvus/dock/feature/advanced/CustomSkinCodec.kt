package ua.corvus.dock.feature.advanced

import java.net.URLDecoder
import java.net.URLEncoder
import ua.corvus.dock.settings.DockShape
import ua.corvus.dock.settings.EmblemKind

object CustomSkinCodec {
    private const val FIELD_SEP = "|"
    private const val LAYER_SEP = ";"
    private const val VALUE_SEP = ","

    fun encode(skins: List<CustomSkin>): String {
        return CustomSkinModel.normalizeList(skins).joinToString("\n", transform = ::encodeSkin)
    }

    fun decode(raw: String?): List<CustomSkin> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return CustomSkinModel.normalizeList(
            text.split('\n').mapNotNull(::decodeSkin),
        )
    }

    private fun encodeSkin(skin: CustomSkin): String {
        val normalized = CustomSkinModel.normalize(skin)
        val layers = normalized.layers.joinToString(LAYER_SEP) { layer ->
            listOf(
                layer.role.id,
                CustomSkinModel.colorHex(layer.color),
                layer.alpha.toString(),
                layer.scale.toString(),
                if (layer.enabled) "1" else "0",
            ).joinToString(VALUE_SEP)
        }
        return listOf(
            encodeText(normalized.id),
            encodeText(normalized.name),
            normalized.shape.id,
            normalized.emblem.id,
            layers,
        ).joinToString(FIELD_SEP)
    }

    private fun decodeSkin(line: String): CustomSkin? {
        val fields = line.split(FIELD_SEP)
        if (fields.size < 5) return null
        val shape = DockShape.fromId(fields[2].trim()) ?: DockShape.CIRCLE
        val emblem = EmblemKind.fromId(fields[3].trim()) ?: EmblemKind.DOT
        val layers = fields[4].split(LAYER_SEP).mapNotNull(::decodeLayer)
        return CustomSkin(
            id = decodeText(fields[0]),
            name = decodeText(fields[1]),
            shape = shape,
            emblem = emblem,
            layers = layers,
        )
    }

    private fun decodeLayer(raw: String): SkinLayer? {
        val fields = raw.split(VALUE_SEP)
        if (fields.size < 5) return null
        val role = LayerRole.fromId(fields[0].trim()) ?: LayerRole.BODY
        val color = CustomSkinModel.parseColorHex(fields[1])
            ?: CustomSkinModel.DEFAULT_LAYER_COLOR
        val alpha = fields[2].toFloatOrNull() ?: 1f
        val scale = fields[3].toFloatOrNull() ?: 1f
        val enabled = fields[4].trim() != "0"
        return CustomSkinModel.normalizeLayer(
            SkinLayer(
                role = role,
                color = color,
                alpha = alpha,
                scale = scale,
                enabled = enabled,
            ),
        )
    }

    private fun encodeText(value: String): String {
        return runCatching { URLEncoder.encode(value, "UTF-8") }
            .getOrDefault(value.replace(FIELD_SEP, "_"))
    }

    private fun decodeText(value: String): String {
        return runCatching { URLDecoder.decode(value, "UTF-8") }
            .getOrDefault(value)
    }
}
