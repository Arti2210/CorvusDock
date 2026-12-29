package ua.corvus.dock.gesture

enum class GestureMode(val id: String) {
    HUAWEI("huawei"),
    GESTURES("gestures"),
    ;

    companion object {
        val byId: Map<String, GestureMode> = entries.associateBy { it.id }

        fun fromId(rawId: String?): GestureMode = rawId?.let { byId[it] } ?: HUAWEI
    }
}
