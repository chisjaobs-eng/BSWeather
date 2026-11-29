package com.brightstar.weather.ui

/**
 * 按天气状态生成背景配色（深色底 + 天气色点缀），保证白色文字始终可读
 */
data class Palette(val top: Int, val bottom: Int, val accent: Int)

object Palettes {

    private val clearDay = Palette(0xFF1B3E73.toInt(), 0xFF3F6D96.toInt(), 0xFFFFC46B.toInt())
    private val partlyDay = Palette(0xFF21405F.toInt(), 0xFF44688A.toInt(), 0xFFFFD08A.toInt())
    private val cloudyDay = Palette(0xFF28394B.toInt(), 0xFF4C6175.toInt(), 0xFFC9D9E8.toInt())
    private val fogDay = Palette(0xFF2E3A43.toInt(), 0xFF52616B.toInt(), 0xFFC8D6DE.toInt())
    private val rainDay = Palette(0xFF1B2836.toInt(), 0xFF3A5468.toInt(), 0xFF6FB3DE.toInt())
    private val stormDay = Palette(0xFF191D2C.toInt(), 0xFF3A4460.toInt(), 0xFF9B8BEE.toInt())
    private val snowDay = Palette(0xFF2A3B4C.toInt(), 0xFF586E83.toInt(), 0xFFE6F2FF.toInt())

    private val clearNight = Palette(0xFF0B1226.toInt(), 0xFF22345A.toInt(), 0xFF7C97D8.toInt())
    private val cloudyNight = Palette(0xFF0A101F.toInt(), 0xFF22303F.toInt(), 0xFF5C7D9B.toInt())
    private val rainNight = Palette(0xFF0A1220.toInt(), 0xFF1E2E40.toInt(), 0xFF4E7EA6.toInt())
    private val snowNight = Palette(0xFF101A2A.toInt(), 0xFF27394C.toInt(), 0xFF9DB8D4.toInt())
    private val stormNight = Palette(0xFF0C0F1E.toInt(), 0xFF2A2C46.toInt(), 0xFF8B7BE8.toInt())

    fun of(code: Int, isDay: Boolean): Palette {
        if (!isDay) {
            return when (code) {
                0, 1 -> clearNight
                2, 3 -> cloudyNight
                in 51..67, in 80..82 -> rainNight
                in 71..77, 85, 86 -> snowNight
                95, 96, 99 -> stormNight
                else -> cloudyNight
            }
        }
        return when (code) {
            0 -> clearDay
            1, 2 -> partlyDay
            3 -> cloudyDay
            45, 48 -> fogDay
            in 51..57 -> rainDay
            in 61..67, in 80..82 -> rainDay
            in 71..77, 85, 86 -> snowDay
            95, 96, 99 -> stormDay
            else -> cloudyDay
        }
    }
}
