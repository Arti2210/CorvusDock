package ua.corvus.dock.feature.feedback

data class SettingsJsonExport(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val settings: Map<String, Any?> = emptyMap(),
) {
    companion object {
        const val FORMAT_ID = "corvusdock.settings"
        const val CURRENT_FORMAT_VERSION = 1
    }
}

object SettingsJsonCodec {
    fun encode(export: SettingsJsonExport): String {
        return buildString {
            append('{')
            append("\"format\":")
            appendJsonString(SettingsJsonExport.FORMAT_ID)
            append(',')
            append("\"formatVersion\":")
            append(export.formatVersion)
            append(',')
            append("\"settings\":{")
            var first = true
            for ((key, value) in export.settings) {
                if (!first) append(',')
                first = false
                appendJsonString(key)
                append(':')
                appendJsonValue(value)
            }
            append('}')
            append('}')
        }
    }

    fun decode(raw: String): SettingsJsonExport? {
        return runCatching {
            val root = JsonParser(raw).parseValue() as? Map<*, *> ?: return null
            val format = root["format"] as? String ?: return null
            if (format != SettingsJsonExport.FORMAT_ID) return null
            val version = (root["formatVersion"] as? Number)?.toInt() ?: return null
            if (version <= 0 || version > SettingsJsonExport.CURRENT_FORMAT_VERSION) return null
            val rawSettings = root["settings"] as? Map<*, *> ?: return null
            val settings = LinkedHashMap<String, Any?>()
            for ((key, value) in rawSettings) {
                if (key !is String) continue
                if (isSupportedValue(value)) settings[key] = value
            }
            SettingsJsonExport(formatVersion = version, settings = settings)
        }.getOrNull()
    }

    private fun isSupportedValue(value: Any?): Boolean {
        return value == null ||
            value is String ||
            value is Boolean ||
            value is Int ||
            value is Long ||
            value is Double
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        for (char in value) {
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20) {
                        append("\\u")
                        append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
        append('"')
    }

    private fun StringBuilder.appendJsonValue(value: Any?) {
        when (value) {
            null -> append("null")
            is String -> appendJsonString(value)
            is Boolean -> append(if (value) "true" else "false")
            is Int, is Long -> append(value.toString())
            is Number -> {
                val number = value.toDouble()
                if (number.isFinite()) append(value.toString()) else append("null")
            }
            else -> append("null")
        }
    }

    private class JsonParser(private val text: String) {
        private var index = 0

        fun parseValue(): Any? {
            skipWhitespace()
            if (index >= text.length) error("Порожній JSON")
            return when (val char = text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expect("true")
                    true
                }
                'f' -> {
                    expect("false")
                    false
                }
                'n' -> {
                    expect("null")
                    null
                }
                else -> {
                    if (char == '-' || char.isDigit()) parseNumber() else error("Некоректний JSON")
                }
            }
        }

        private fun parseObject(): Map<String, Any?> {
            index++
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                index++
                return result
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                if (peek() != ':') error("Очікувалось :")
                index++
                val value = parseValue()
                result[key] = value
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> {
                        index++
                        return result
                    }
                    else -> error("Некоректний об'єкт")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            index++
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                index++
                return result
            }
            while (true) {
                result += parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> {
                        index++
                        return result
                    }
                    else -> error("Некоректний масив")
                }
            }
        }

        private fun parseString(): String {
            if (peek() != '"') error("Очікувався рядок")
            index++
            val builder = StringBuilder()
            while (index < text.length) {
                val char = text[index++]
                when (char) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (index >= text.length) error("Обрив екранування")
                        when (val escaped = text[index++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) error("Некоректний \\u")
                                val hex = text.substring(index, index + 4)
                                index += 4
                                builder.append(hex.toInt(16).toChar())
                            }
                            else -> error("Невідоме екранування: $escaped")
                        }
                    }
                    else -> builder.append(char)
                }
            }
            error("Незакритий рядок")
        }

        private fun parseNumber(): Number {
            val start = index
            if (peek() == '-') index++
            while (index < text.length && text[index].isDigit()) index++
            var isFloat = false
            if (index < text.length && text[index] == '.') {
                isFloat = true
                index++
                while (index < text.length && text[index].isDigit()) index++
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                isFloat = true
                index++
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index++
                while (index < text.length && text[index].isDigit()) index++
            }
            val token = text.substring(start, index)
            if (token.isEmpty() || token == "-") error("Некоректне число")
            if (!isFloat) {
                token.toIntOrNull()?.let { return it }
                token.toLongOrNull()?.let { return it }
            }
            return token.toDouble()
        }

        private fun expect(expected: String) {
            if (!text.startsWith(expected, index)) error("Очікувалось $expected")
            index += expected.length
        }

        private fun peek(): Char {
            if (index >= text.length) error("Неочікуваний кінець JSON")
            return text[index]
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index++
        }
    }
}
