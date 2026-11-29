package com.brightstar.weather.util

/**
 * WMO 天气代码对照（Open-Meteo 使用 WMO Weather interpretation codes）
 */
data class WeatherInfo(val label: String, val dayIcon: String, val nightIcon: String) {

    companion object {

        fun of(code: Int): WeatherInfo = when (code) {
            0 -> WeatherInfo("晴", "☀️", "🌙")
            1 -> WeatherInfo("晴间多云", "🌤️", "🌙")
            2 -> WeatherInfo("多云", "⛅", "☁️")
            3 -> WeatherInfo("阴", "☁️", "☁️")
            45 -> WeatherInfo("雾", "🌫️", "🌫️")
            48 -> WeatherInfo("冻雾", "🌫️", "🌫️")
            51 -> WeatherInfo("轻微毛毛雨", "🌦️", "🌦️")
            53 -> WeatherInfo("毛毛雨", "🌦️", "🌦️")
            55 -> WeatherInfo("浓毛毛雨", "🌧️", "🌧️")
            56, 57 -> WeatherInfo("冻毛毛雨", "🌧️", "🌧️")
            61 -> WeatherInfo("小雨", "🌦️", "🌧️")
            63 -> WeatherInfo("中雨", "🌧️", "🌧️")
            65 -> WeatherInfo("大雨", "🌧️", "🌧️")
            66, 67 -> WeatherInfo("冻雨", "🌧️", "🌧️")
            71 -> WeatherInfo("小雪", "🌨️", "🌨️")
            73 -> WeatherInfo("中雪", "🌨️", "🌨️")
            75 -> WeatherInfo("大雪", "❄️", "❄️")
            77 -> WeatherInfo("米雪", "🌨️", "🌨️")
            80 -> WeatherInfo("阵雨", "🌦️", "🌧️")
            81 -> WeatherInfo("强阵雨", "🌧️", "🌧️")
            82 -> WeatherInfo("暴雨", "⛈️", "⛈️")
            85 -> WeatherInfo("阵雪", "🌨️", "🌨️")
            86 -> WeatherInfo("强阵雪", "❄️", "❄️")
            95 -> WeatherInfo("雷阵雨", "⛈️", "⛈️")
            96, 99 -> WeatherInfo("雷雨伴冰雹", "⛈️", "⛈️")
            else -> WeatherInfo("未知", "🌡️", "🌡️")
        }
    }
}

object Wind {
    private val names = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")

    fun direction(degrees: Int): String {
        val normalized = ((degrees % 360) + 360) % 360
        val index = ((normalized + 22.5) / 45.0).toInt() % 8
        return names[index]
    }

    fun describe(degrees: Int): String = direction(degrees) + "风"
}
