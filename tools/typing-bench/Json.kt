package org.json

class JSONObject() {
    constructor(text: String) : this() { throw UnsupportedOperationException(text.take(0)) }
    constructor(map: Map<*, *>) : this()
    fun put(key: String, value: Any?): JSONObject = this
    fun keys(): Iterator<String> = emptyList<String>().iterator()
    fun getJSONObject(key: String): JSONObject = this
    fun optJSONObject(key: String): JSONObject? = null
    fun optJSONArray(key: String): JSONArray? = null
    fun getString(key: String) = ""
    fun getDouble(key: String) = 0.0
    fun optLong(key: String, fallback: Long) = fallback
    fun optInt(key: String, fallback: Int) = fallback
    fun getInt(key: String) = 0
    fun getJSONArray(key: String) = JSONArray()
}

class JSONArray {
    fun put(value: Any?): JSONArray = this
    fun getDouble(index: Int) = 0.0
    fun optDouble(index: Int, fallback: Double) = fallback
    fun getString(index: Int) = ""
    fun length() = 0
}
