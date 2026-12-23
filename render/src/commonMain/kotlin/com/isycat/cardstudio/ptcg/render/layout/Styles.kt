package com.isycat.cardstudio.ptcg.render.layout

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * A design's merged styles (or one component's part of them), read the way the site's components read them: a missing
 * key is undefined, so each reader has the component's own default.
 */
class Styles(val json: JsonObject) {
    operator fun get(key: String): Styles = Styles(json[key] as? JsonObject ?: EMPTY_OBJECT)

    fun has(key: String) = json[key] != null && json[key] !is JsonNull

    fun obj(key: String): Styles? = (json[key] as? JsonObject)?.let(::Styles)

    fun num(key: String): Double? = (json[key] as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull

    fun num(key: String, default: Double): Double = num(key) ?: default

    fun int(key: String): Int? = num(key)?.toInt()

    fun str(key: String): String? = (json[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    fun bool(key: String): Boolean = (json[key] as? JsonPrimitive)?.booleanOrNull ?: false

    fun boolOrNull(key: String): Boolean? = (json[key] as? JsonPrimitive)?.booleanOrNull

    fun list(key: String): JsonArray? = json[key] as? JsonArray

    fun nums(key: String): List<Double>? = list(key)?.map { (it as? JsonPrimitive)?.doubleOrNull ?: 0.0 }

    /** True unless the styles say `isVisible: false`. */
    val isVisible: Boolean get() = boolOrNull("isVisible") ?: true

    val isHidden: Boolean get() = bool("isHidden")

    /** These styles with [over] merged on top, the site's way. */
    fun merged(over: JsonObject?): Styles = if (over == null) this else Styles(merge(json, over))

    /** These styles with one key set. */
    fun with(key: String, value: JsonElement): Styles = Styles(JsonObject(json + (key to value)))

    override fun toString() = json.toString()

    companion object {
        val EMPTY_OBJECT = JsonObject(emptyMap())
        val EMPTY = Styles(EMPTY_OBJECT)

        /** The site's `merge`: objects merge deeply; anything else (arrays too) replaces; null removes. */
        fun merge(base: JsonObject, over: JsonObject): JsonObject {
            val out = LinkedHashMap(base)
            for ((k, v) in over) {
                when (v) {
                    is JsonObject -> out[k] = merge(base[k] as? JsonObject ?: EMPTY_OBJECT, v)
                    is JsonNull -> out.remove(k)
                    else -> out[k] = v
                }
            }
            return JsonObject(out)
        }
    }
}
