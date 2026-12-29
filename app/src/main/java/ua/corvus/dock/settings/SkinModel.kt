package ua.corvus.dock.settings

import org.json.JSONArray
import org.json.JSONObject

enum class SkinId(val id: String) {
    CROW_WING("crow_wing"),
    PUPIL("pupil"),
    FACETS("facets"),
    HUAWEI_CLASSIC("huawei_classic"),
    GLASS("glass"),
    TITAN("titan"),
    AMBER("amber"),
    TACTICAL("tactical"),
    ECLIPSE("eclipse"),
    RAVEN("raven"),
    ;

    companion object {
        val byId: Map<String, SkinId> = entries.associateBy { it.id }

        fun fromId(rawId: String?): SkinId? = rawId?.let { byId[it] }
    }
}

enum class DockShape(val id: String) {
    CIRCLE("circle"),
    SQUIRCLE("squircle"),
    HEXAGON("hexagon"),
    CAPSULE("capsule"),
    ;

    companion object {
        fun fromId(rawId: String?): DockShape? = entries.firstOrNull { it.id == rawId }
    }
}

enum class EmblemKind(val id: String) {
    DOT("dot"),
    RING("ring"),
    CROW("crow"),
    NONE("none"),
    CUSTOM_IMAGE("custom_image"),
    ;

    companion object {
        fun fromId(rawId: String?): EmblemKind? = entries.firstOrNull { it.id == rawId }
    }
}

data class SkinSpec(
    val id: String,
    val name: String = "",
    val shape: DockShape = DockShape.CIRCLE,
    val colors: List<Int> = emptyList(),
    val emblem: EmblemKind = EmblemKind.DOT,
    val params: Map<String, Float> = emptyMap(),
)

data class SkinExport(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val skins: List<SkinSpec> = emptyList(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object SkinExportCodec {
    fun encode(export: SkinExport): String {
        val root = JSONObject()
        root.put("schemaVersion", export.schemaVersion)
        val array = JSONArray()
        for (skin in export.skins) {
            val item = JSONObject()
            item.put("id", skin.id)
            item.put("name", skin.name)
            item.put("shape", skin.shape.id)
            item.put("emblem", skin.emblem.id)
            val colors = JSONArray()
            for (color in skin.colors) colors.put(color)
            item.put("colors", colors)
            val params = JSONObject()
            for ((key, value) in skin.params) params.put(key, value.toDouble())
            item.put("params", params)
            array.put(item)
        }
        root.put("skins", array)
        return root.toString()
    }

    fun decode(raw: String): SkinExport? = runCatching {
        val root = JSONObject(raw)
        val schemaVersion = root.optInt("schemaVersion", SkinExport.CURRENT_SCHEMA_VERSION)
        require(schemaVersion > 0)
        val array = root.optJSONArray("skins") ?: JSONArray()
        val skins = ArrayList<SkinSpec>()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val id = item.optString("id", "").trim()
            if (id.isEmpty()) continue
            val colorsArray = item.optJSONArray("colors") ?: JSONArray()
            val colors = ArrayList<Int>()
            for (colorIndex in 0 until colorsArray.length()) {
                colors += colorsArray.optInt(colorIndex, 0)
            }
            val paramsObject = item.optJSONObject("params") ?: JSONObject()
            val params = LinkedHashMap<String, Float>()
            val keys = paramsObject.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = paramsObject.optDouble(key, Double.NaN).toFloat()
                if (value.isFinite()) params[key] = value
            }
            skins += SkinSpec(
                id = id,
                name = item.optString("name", ""),
                shape = DockShape.fromId(item.optString("shape", "")) ?: DockShape.CIRCLE,
                colors = colors,
                emblem = EmblemKind.fromId(item.optString("emblem", "")) ?: EmblemKind.DOT,
                params = params,
            )
        }
        SkinExport(schemaVersion = schemaVersion, skins = skins)
    }.getOrNull()
}
