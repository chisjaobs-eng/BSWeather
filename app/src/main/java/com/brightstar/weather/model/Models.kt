package com.brightstar.weather.model

import org.json.JSONObject

/**
 * 一个地点（模糊搜索结果或定位结果）
 */
data class Place(
    val name: String,
    val admin1: String?,
    val country: String?,
    val lat: Double,
    val lon: Double,
    val timezone: String? = null
) {

    /** 展示用名称，例如 “杭州 · 浙江省” */
    fun displayName(): String {
        val extra = admin1?.takeIf { it.isNotBlank() && it != name && it != country }
        return if (extra != null) "$name · $extra" else name
    }

    /** 同一地点判定（精度约 1km） */
    fun isSameAs(other: Place?): Boolean {
        if (other == null) return false
        return kotlin.math.abs(lat - other.lat) < 0.01 && kotlin.math.abs(lon - other.lon) < 0.01
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("admin1", admin1.orEmpty())
        put("country", country.orEmpty())
        put("lat", lat)
        put("lon", lon)
        put("tz", timezone.orEmpty())
    }

    companion object {
        fun fromJson(o: JSONObject): Place = Place(
            name = o.optString("name", "未知地点"),
            admin1 = o.optString("admin1").takeIf { it.isNotBlank() },
            country = o.optString("country").takeIf { it.isNotBlank() },
            lat = o.optDouble("lat", 0.0),
            lon = o.optDouble("lon", 0.0),
            timezone = o.optString("tz").takeIf { it.isNotBlank() }
        )
    }
}

/** 当前实况 */
data class Current(
    val temp: Double,
    val feels: Double,
    val humidity: Int,
    val windSpeed: Double,
    val windDir: Int,
    val pressure: Double,
    val cloud: Int,
    val precipitation: Double,
    val code: Int,
    val isDay: Boolean
)

/** 单日预报 */
data class Daily(
    val date: String,
    val code: Int,
    val tMax: Double,
    val tMin: Double,
    val pop: Int,
    val sunrise: String,
    val sunset: String
)

/** 一次完整的天气数据 */
data class WeatherData(
    val place: Place,
    val current: Current,
    val daily: List<Daily>,
    val timezone: String
)
