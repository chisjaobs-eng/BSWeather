package com.brightstar.weather.data

import com.brightstar.weather.model.Current
import com.brightstar.weather.model.Daily
import com.brightstar.weather.model.Place
import com.brightstar.weather.model.WeatherData
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ApiException(message: String) : Exception(message)

/**
 * Open-Meteo 开放接口封装：完全免费、无需 API Key。
 * - Geocoding：支持中英文模糊搜索（"杭州"、"西湖"、"hangzhou" 均可）
 * - Forecast：当前实况 + 7 天预报
 */
object OpenMeteoApi {

    private const val GEO_URL = "https://geocoding-api.open-meteo.com/v1/search"
    private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"

    /** 模糊搜索地点，返回最多 8 条候选 */
    fun searchPlaces(query: String): List<Place> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "$GEO_URL?name=$encoded&count=8&language=zh&format=json"
        val root = JSONObject(httpGet(url))
        val arr = root.optJSONArray("results") ?: return emptyList()
        val result = ArrayList<Place>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            result.add(
                Place(
                    name = name,
                    admin1 = o.optString("admin1").takeIf { it.isNotBlank() && it != "null" },
                    country = o.optString("country").takeIf { it.isNotBlank() && it != "null" },
                    lat = o.optDouble("latitude"),
                    lon = o.optDouble("longitude"),
                    timezone = o.optString("timezone").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return result
    }

    /** 拉取原始 JSON（便于本地缓存） */
    fun fetchForecastJson(lat: Double, lon: Double): String {
        val url = buildString {
            append(FORECAST_URL)
            append("?latitude=").append(lat)
            append("&longitude=").append(lon)
            append("&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,")
            append("weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,is_day")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,")
            append("precipitation_probability_max,sunrise,sunset")
            append("&timezone=auto&forecast_days=7&wind_speed_unit=kmh")
        }
        return httpGet(url)
    }

    private fun httpGet(urlStr: String): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 15000
                instanceFollowRedirects = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "ClearPaneWeather/1.0 (Android)")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val body = runCatching {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }
                }.getOrNull().orEmpty()
                val reason = runCatching { JSONObject(body).optString("reason") }.getOrNull()
                throw ApiException("服务返回 $code${if (reason.isNullOrBlank()) "" else "：$reason"}")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }
}

object WeatherParser {

    fun parse(json: String, place: Place): WeatherData {
        val root = JSONObject(json)
        val cur = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")

        val current = Current(
            temp = cur.getDouble("temperature_2m"),
            feels = cur.optDouble("apparent_temperature", cur.getDouble("temperature_2m")),
            humidity = cur.optInt("relative_humidity_2m", 0),
            windSpeed = cur.optDouble("wind_speed_10m", 0.0),
            windDir = cur.optInt("wind_direction_10m", 0),
            pressure = cur.optDouble("pressure_msl", 0.0),
            cloud = cur.optInt("cloud_cover", 0),
            precipitation = cur.optDouble("precipitation", 0.0),
            code = cur.getInt("weather_code"),
            isDay = cur.optInt("is_day", 1) == 1
        )

        val dates = daily.getJSONArray("time")
        val maxs = daily.getJSONArray("temperature_2m_max")
        val mins = daily.getJSONArray("temperature_2m_min")
        val codes = daily.getJSONArray("weather_code")
        val pops = daily.optJSONArray("precipitation_probability_max")
        val rises = daily.optJSONArray("sunrise")
        val sets = daily.optJSONArray("sunset")

        val days = ArrayList<Daily>(7)
        val count = dates.length().coerceAtMost(7)
        for (i in 0 until count) {
            days.add(
                Daily(
                    date = dates.optString(i),
                    code = codes.optInt(i),
                    tMax = maxs.optDouble(i, Double.NaN),
                    tMin = mins.optDouble(i, Double.NaN),
                    pop = pops?.optInt(i, 0) ?: 0,
                    sunrise = rises?.optString(i).orEmpty(),
                    sunset = sets?.optString(i).orEmpty()
                )
            )
        }

        return WeatherData(
            place = place,
            current = current,
            daily = days,
            timezone = root.optString("timezone", "")
        )
    }
}
