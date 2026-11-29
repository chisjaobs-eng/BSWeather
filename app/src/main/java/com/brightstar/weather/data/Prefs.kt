package com.brightstar.weather.data

import android.content.Context
import com.brightstar.weather.model.Place
import org.json.JSONObject

/**
 * 轻量本地存储：记住最后一次查看的地点 + 最后一次成功的天气响应（离线可看）
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("clearpane_weather", Context.MODE_PRIVATE)

    data class CacheEntry(val json: String, val place: Place, val savedAt: Long)

    fun savePlace(place: Place) {
        sp.edit().putString(KEY_PLACE, place.toJson().toString()).apply()
    }

    fun loadPlace(): Place? {
        val raw = sp.getString(KEY_PLACE, null) ?: return null
        return runCatching { Place.fromJson(JSONObject(raw)) }.getOrNull()
    }

    fun saveCache(json: String, place: Place, savedAt: Long) {
        sp.edit()
            .putString(KEY_CACHE_JSON, json)
            .putString(KEY_CACHE_PLACE, place.toJson().toString())
            .putLong(KEY_CACHE_AT, savedAt)
            .apply()
    }

    fun loadCache(): CacheEntry? {
        val json = sp.getString(KEY_CACHE_JSON, null) ?: return null
        val placeRaw = sp.getString(KEY_CACHE_PLACE, null) ?: return null
        val place = runCatching { Place.fromJson(JSONObject(placeRaw)) }.getOrNull() ?: return null
        return CacheEntry(json, place, sp.getLong(KEY_CACHE_AT, 0L))
    }

    private companion object {
        const val KEY_PLACE = "last_place"
        const val KEY_CACHE_JSON = "cache_json"
        const val KEY_CACHE_PLACE = "cache_place"
        const val KEY_CACHE_AT = "cache_at"
    }
}
