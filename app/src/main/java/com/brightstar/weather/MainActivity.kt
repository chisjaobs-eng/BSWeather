package com.brightstar.weather

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.brightstar.weather.data.ApiException
import com.brightstar.weather.data.OpenMeteoApi
import com.brightstar.weather.data.Prefs
import com.brightstar.weather.data.WeatherParser
import com.brightstar.weather.databinding.ActivityMainBinding
import com.brightstar.weather.databinding.ItemDailyBinding
import com.brightstar.weather.databinding.ItemStatBinding
import com.brightstar.weather.databinding.ItemSuggestionBinding
import com.brightstar.weather.model.Current
import com.brightstar.weather.model.Daily
import com.brightstar.weather.model.Place
import com.brightstar.weather.model.WeatherData
import com.brightstar.weather.ui.Palettes
import com.brightstar.weather.ui.BackdropView
import com.brightstar.weather.util.WeatherInfo
import com.brightstar.weather.util.Wind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs

    private var place: Place? = null
    private var searchJob: Job? = null
    private var weatherJob: Job? = null
    private var hasRenderedData = false

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) locate() else toast("未授予定位权限，可直接搜索城市")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        setupViews()

        val startPlace = prefs.loadPlace() ?: DEFAULT_PLACE
        loadWeather(startPlace, showCacheFirst = true)
    }

    private fun setupViews() {
        binding.swipe.setColorSchemeColors(0xFFFFFFFF.toInt())
        binding.swipe.setProgressBackgroundColorSchemeColor(0xFF20304A.toInt())
        binding.swipe.setOnRefreshListener {
            val p = place
            if (p == null) binding.swipe.isRefreshing = false else loadWeather(p, showCacheFirst = false)
        }

        binding.btnSearch.setOnClickListener { doSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch()
                true
            } else {
                false
            }
        }
        binding.btnLocate.setOnClickListener { onLocateClick() }
        binding.tvError.setOnClickListener { binding.tvError.visibility = View.GONE }
    }

    // ---------------------------------------------------------------- 数据加载

    private fun loadWeather(target: Place, showCacheFirst: Boolean) {
        place = target
        weatherJob?.cancel()
        binding.tvError.visibility = View.GONE
        binding.tvPlace.text = target.displayName()

        if (showCacheFirst) {
            prefs.loadCache()?.let { cache ->
                if (cache.place.isSameAs(target)) {
                    runCatching { WeatherParser.parse(cache.json, cache.place) }
                        .getOrNull()
                        ?.let { render(it, cache.savedAt, cached = true) }
                }
            }
        }

        binding.pbLoading.visibility = View.VISIBLE
        weatherJob = lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val json = OpenMeteoApi.fetchForecastJson(target.lat, target.lon)
                    val data = WeatherParser.parse(json, target)
                    prefs.saveCache(json, target, System.currentTimeMillis())
                    data
                }
            }
            binding.pbLoading.visibility = View.GONE
            if (binding.swipe.isRefreshing) binding.swipe.isRefreshing = false
            result
                .onSuccess { data -> render(data, System.currentTimeMillis(), cached = false) }
                .onFailure { error -> handleError(error) }
        }
    }

    private fun handleError(error: Throwable) {
        val message = when (error) {
            is UnknownHostException -> "无法连接网络，请检查网络后下拉刷新"
            is SocketTimeoutException -> "网络请求超时，请稍后重试"
            is ApiException -> error.message ?: "服务返回异常"
            else -> error.message?.takeIf { it.isNotBlank() } ?: "加载失败，请稍后重试"
        }
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
        if (!hasRenderedData) {
            binding.tvUpdated.text = "暂无数据"
        }
    }

    // ---------------------------------------------------------------- 渲染

    private fun render(data: WeatherData, renderedAt: Long, cached: Boolean) {
        hasRenderedData = true
        val current = data.current
        val info = WeatherInfo.of(current.code)
        val palette = Palettes.of(current.code, current.isDay)
        binding.backdrop.setPalette(palette.top, palette.bottom, palette.accent)
        window.statusBarColor = palette.top
        window.navigationBarColor = palette.top

        binding.tvPlace.text = data.place.displayName()
        binding.tvTemp.text = "${current.temp.roundToInt()}°"
        binding.tvCondition.text = info.label
        binding.tvIcon.text = if (current.isDay) info.dayIcon else info.nightIcon
        binding.tvFeels.text = "体感 ${current.feels.roundToInt()}° · 云量 ${current.cloud}%"

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val stamp = timeFormat.format(Date(renderedAt))
        binding.tvUpdated.text = if (cached) "离线缓存 · 更新于 $stamp" else "更新于 $stamp"

        renderStats(current, data.daily.firstOrNull())
        renderDaily(data.daily)
    }

    private fun renderStats(current: Current, today: Daily?) {
        val sunrise = today?.sunrise?.takeLast(5)?.takeIf { it.length >= 4 } ?: "--:--"
        val sunset = today?.sunset?.takeLast(5)?.takeIf { it.length >= 4 } ?: "--:--"
        val items = listOf(
            "湿度" to "${current.humidity}%",
            "风" to "${current.windSpeed.roundToInt()}km/h ${Wind.direction(current.windDir)}",
            "降水概率" to "${today?.pop ?: 0}%",
            "气压" to "${current.pressure.roundToInt()}hPa",
            "日出" to sunrise,
            "日落" to sunset
        )

        binding.llStats.removeAllViews()
        items.chunked(3).forEachIndexed { rowIndex, rowItems ->
            val rowView = LinearLayout(this)
            rowView.orientation = LinearLayout.HORIZONTAL
            rowView.weightSum = 3f
            rowItems.forEach { (label, value) ->
                val cell = ItemStatBinding.inflate(layoutInflater, rowView, false)
                cell.tvStatLabel.text = label
                cell.tvStatValue.text = value
                rowView.addView(
                    cell.root,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                )
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            if (rowIndex > 0) lp.topMargin = dp(14)
            binding.llStats.addView(rowView, lp)
        }
    }

    private fun renderDaily(days: List<Daily>) {
        binding.llDaily.removeAllViews()
        val inputFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dateFormat = SimpleDateFormat("M/d", Locale.getDefault())
        val weekFormat = SimpleDateFormat("EEE", Locale.CHINA)

        days.forEachIndexed { index, day ->
            val item = ItemDailyBinding.inflate(layoutInflater, binding.llDaily, false)
            val date = runCatching { inputFormat.parse(day.date) }.getOrNull()
            item.tvDayName.text = when (index) {
                0 -> "今天"
                1 -> "明天"
                else -> date?.let { weekFormat.format(it) } ?: "--"
            }
            item.tvDayDate.text = date?.let { dateFormat.format(it) } ?: day.date
            val info = WeatherInfo.of(day.code)
            item.tvIcon.text = info.dayIcon
            item.tvCond.text = info.label
            item.tvPop.text = if (day.pop > 0) "${day.pop}%" else ""
            item.tvRange.text = "${day.tMin.roundToInt()}° / ${day.tMax.roundToInt()}°"
            binding.llDaily.addView(item.root)

            if (index != days.lastIndex) {
                val divider = View(this)
                divider.setBackgroundColor(0x1AFFFFFF)
                binding.llDaily.addView(
                    divider,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                )
            }
        }
    }

    // ---------------------------------------------------------------- 模糊搜索

    private fun doSearch() {
        val query = binding.etSearch.text.toString().trim()
        if (query.isEmpty()) {
            toast("请输入城市或地区名称")
            return
        }
        hideKeyboard()
        binding.llSuggestions.visibility = View.GONE
        binding.tvError.visibility = View.GONE
        binding.pbLoading.visibility = View.VISIBLE

        searchJob?.cancel()
        searchJob = lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { OpenMeteoApi.searchPlaces(query) }
            }
            binding.pbLoading.visibility = View.GONE
            outcome.onSuccess { results ->
                when {
                    results.isEmpty() -> showError("没有找到「$query」，试试更完整的写法，如「杭州 西湖」")
                    results.size == 1 -> pick(results.first())
                    else -> showSuggestions(results)
                }
            }.onFailure { handleError(it) }
        }
    }

    private fun showSuggestions(results: List<Place>) {
        binding.llSuggestions.removeAllViews()
        results.take(8).forEach { candidate ->
            val item = ItemSuggestionBinding.inflate(layoutInflater, binding.llSuggestions, false)
            item.tvSugName.text = candidate.name
            item.tvSugMeta.text = listOfNotNull(candidate.admin1, candidate.country)
                .filter { it.isNotBlank() && it != candidate.name }
                .distinct()
                .joinToString(" · ")
                .ifBlank { "—" }
            item.root.setOnClickListener {
                binding.llSuggestions.visibility = View.GONE
                hideKeyboard()
                pick(candidate)
            }
            binding.llSuggestions.addView(item.root)
        }
        binding.llSuggestions.visibility = View.VISIBLE
    }

    private fun pick(target: Place) {
        binding.llSuggestions.visibility = View.GONE
        binding.etSearch.setText(target.name)
        binding.etSearch.clearFocus()
        hideKeyboard()
        prefs.savePlace(target)
        loadWeather(target, showCacheFirst = false)
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
    }

    // ---------------------------------------------------------------- 定位

    private fun onLocateClick() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        locate()
    }

    private fun locate() {
        val manager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (manager == null) {
            toast("当前设备不支持定位，请直接搜索城市")
            return
        }

        var best: Location? = null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (provider in providers) {
            try {
                if (!manager.isProviderEnabled(provider)) continue
                val location = manager.getLastKnownLocation(provider) ?: continue
                val currentBest = best
                if (currentBest == null || location.time > currentBest.time) best = location
            } catch (e: SecurityException) {
                // 权限被回收，忽略
            } catch (e: Exception) {
                // 部分设备 provider 不可用时抛异常，忽略即可
            }
        }

        val location = best
        if (location == null) {
            toast("暂时拿不到定位，请开启定位服务后重试，或直接搜索城市")
            return
        }

        val name = runCatching { reverseGeocode(location.latitude, location.longitude) }.getOrNull()
        val target = Place(
            name = name ?: "当前位置",
            admin1 = null,
            country = null,
            lat = location.latitude,
            lon = location.longitude
        )
        toast("已定位到 ${target.name}")
        pick(target)
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocode(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(this, Locale.getDefault())
        val addresses = geocoder.getFromLocation(lat, lon, 1)
        val address = addresses?.firstOrNull() ?: return null
        val candidates = listOfNotNull(
            address.locality,
            address.subAdminArea,
            address.adminArea
        )
        return candidates.firstOrNull { it.isNotBlank() && !it.all { c -> c.isDigit() } }
    }

    // ---------------------------------------------------------------- 工具方法

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        searchJob?.cancel()
        weatherJob?.cancel()
    }

    private companion object {
        val DEFAULT_PLACE = Place(
            name = "北京",
            admin1 = "北京市",
            country = "中国",
            lat = 39.9042,
            lon = 116.4074
        )
    }
}
