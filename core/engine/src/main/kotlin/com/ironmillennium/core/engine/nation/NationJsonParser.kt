package com.ironmillennium.core.engine.nation

sealed interface JsonValue {
    fun asString(): String? = (this as? JsonString)?.value
    fun asDouble(): Double? = (this as? JsonNumber)?.value
    fun asInt(): Int? = (this as? JsonNumber)?.value?.toInt()
    fun asLong(): Long? = (this as? JsonNumber)?.value?.toLong()
    fun asBoolean(): Boolean? = (this as? JsonBoolean)?.value
    fun asObject(): JsonObject? = this as? JsonObject
    fun asArray(): JsonArray? = this as? JsonArray
}

data class JsonObject(val values: Map<String, JsonValue>) : JsonValue {
    fun getString(key: String, default: String = ""): String = values[key]?.asString() ?: default
    fun getDouble(key: String, default: Double = 0.0): Double = values[key]?.asDouble() ?: default
    fun getInt(key: String, default: Int = 0): Int = values[key]?.asInt() ?: default
    fun getLong(key: String, default: Long = 0L): Long = values[key]?.asLong() ?: default
    fun getBoolean(key: String, default: Boolean = false): Boolean = values[key]?.asBoolean() ?: default
    fun getObject(key: String): JsonObject? = values[key]?.asObject()
    fun getArray(key: String): JsonArray? = values[key]?.asArray()

    fun getStringList(key: String): List<String> {
        val arr = getArray(key) ?: return emptyList()
        return arr.elements.mapNotNull { it.asString() }
    }

    fun getDoubleMap(key: String): Map<String, Double> {
        val obj = getObject(key) ?: return emptyMap()
        val result = mutableMapOf<String, Double>()
        for ((k, v) in obj.values) {
            v.asDouble()?.let { result[k] = it }
        }
        return result
    }
}

data class JsonArray(val elements: List<JsonValue>) : JsonValue

data class JsonString(val value: String) : JsonValue

data class JsonNumber(val value: Double) : JsonValue

data class JsonBoolean(val value: Boolean) : JsonValue

object JsonNull : JsonValue

class NationJsonParser(private val src: String) {
    private var pos: Int = 0

    companion object {
        fun parse(json: String): JsonValue {
            return NationJsonParser(json).parseValue()
        }

        fun parseObject(json: String): JsonObject {
            val v = parse(json)
            if (v is JsonObject) return v
            throw IllegalArgumentException("Expected JSON object, got: ${v::class.simpleName}")
        }
    }

    private fun skipWhitespace() {
        while (pos < src.length) {
            when (src[pos]) {
                ' ', '\t', '\r', '\n' -> pos++
                '/' -> {
                    if (pos + 1 < src.length && src[pos + 1] == '/') {
                        pos += 2
                        while (pos < src.length && src[pos] != '\n') pos++
                    } else if (pos + 1 < src.length && src[pos + 1] == '*') {
                        pos += 2
                        while (pos + 1 < src.length && !(src[pos] == '*' && src[pos + 1] == '/')) pos++
                        pos += 2
                    } else {
                        return
                    }
                }
                else -> return
            }
        }
    }

    fun parseValue(): JsonValue {
        skipWhitespace()
        if (pos >= src.length) throw IllegalArgumentException("Unexpected EOF while parsing JSON")

        return when (val ch = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't', 'f' -> parseBoolean()
            'n' -> parseNull()
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected character '$ch' at position $pos")
        }
    }

    private fun parseObject(): JsonObject {
        consume('{')
        skipWhitespace()
        val map = LinkedHashMap<String, JsonValue>()
        if (pos < src.length && src[pos] == '}') {
            pos++
            return JsonObject(map)
        }

        while (pos < src.length) {
            skipWhitespace()
            if (src[pos] != '"') throw IllegalArgumentException("Expected string key at position $pos")
            val key = (parseString() as JsonString).value
            skipWhitespace()
            consume(':')
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else if (pos < src.length && src[pos] == '}') {
                pos++
                break
            } else {
                throw IllegalArgumentException("Expected ',' or '}' at position $pos")
            }
        }
        return JsonObject(map)
    }

    private fun parseArray(): JsonArray {
        consume('[')
        skipWhitespace()
        val list = ArrayList<JsonValue>()
        if (pos < src.length && src[pos] == ']') {
            pos++
            return JsonArray(list)
        }

        while (pos < src.length) {
            val value = parseValue()
            list.add(value)
            skipWhitespace()
            if (pos < src.length && src[pos] == ',') {
                pos++
            } else if (pos < src.length && src[pos] == ']') {
                pos++
                break
            } else {
                throw IllegalArgumentException("Expected ',' or ']' at position $pos")
            }
        }
        return JsonArray(list)
    }

    private fun parseString(): JsonString {
        consume('"')
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos++]
            if (ch == '"') {
                return JsonString(sb.toString())
            }
            if (ch == '\\') {
                if (pos >= src.length) throw IllegalArgumentException("Unterminated escape sequence")
                when (val esc = src[pos++]) {
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    '/' -> sb.append('/')
                    'b' -> sb.append('\b')
                    'f' -> sb.append('\u000C')
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                        val hex = src.substring(pos, pos + 4)
                        pos += 4
                        sb.append(hex.toInt(16).toChar())
                    }
                    else -> sb.append(esc)
                }
            } else {
                sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string literal")
    }

    private fun parseNumber(): JsonNumber {
        val start = pos
        if (src[pos] == '-') pos++
        while (pos < src.length && src[pos] in '0'..'9') pos++
        if (pos < src.length && src[pos] == '.') {
            pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            pos++
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
            while (pos < src.length && src[pos] in '0'..'9') pos++
        }
        val numStr = src.substring(start, pos)
        val d = numStr.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number: $numStr")
        return JsonNumber(d)
    }

    private fun parseBoolean(): JsonBoolean {
        if (src.startsWith("true", pos)) {
            pos += 4
            return JsonBoolean(true)
        }
        if (src.startsWith("false", pos)) {
            pos += 5
            return JsonBoolean(false)
        }
        throw IllegalArgumentException("Expected boolean at position $pos")
    }

    private fun parseNull(): JsonNull {
        if (src.startsWith("null", pos)) {
            pos += 4
            return JsonNull
        }
        throw IllegalArgumentException("Expected null at position $pos")
    }

    private fun consume(expected: Char) {
        if (pos >= src.length || src[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at position $pos, but found '${if (pos < src.length) src[pos] else "EOF"}'")
        }
        pos++
    }
}
