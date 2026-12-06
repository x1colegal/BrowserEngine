package com.x1colegal.browserengine

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.mozilla.geckoview.GeckoWebExecutor

@Immutable
internal data class HomeEntry(
    val title: String,
    val details: String,
    val url: String?,
    val imageUrl: String? = null
)

@Immutable
internal data class HomeSection(val title: String, val source: HomeEntry, val entries: List<HomeEntry>)

@Immutable
internal data class WeatherInfo(
    val location: String,
    val temperatureC: Double,
    val feelsLikeC: Double?,
    val humidity: Int?,
    val windKmh: Double?,
    val pressureHpa: Double?,
    val cloudCover: Int?,
    val precipitationMm: Double?,
    val isDay: Boolean,
    val condition: String,
    val icon: String,
    val updatedAt: String,
    val details: List<Pair<String, String>>,
    val daily: List<WeatherDay>,
    val airQualityIndex: Int?
)

@Immutable
internal data class WeatherDay(
    val date: String,
    val highC: Double,
    val lowC: Double,
    val condition: String,
    val icon: String,
    val precipitationChance: Int?,
    val details: List<Pair<String, String>>
)

@Immutable
internal data class HomeFeedData(
    val sections: List<HomeSection>
)

internal fun JSONObject.toWeatherInfo(): WeatherInfo? {
    val location = optString("location").takeIf { it.isNotBlank() && it != "null" } ?: return null
    val temp = optDouble("temperature_c")
    if (temp.isNaN()) return null
    return WeatherInfo(
        location = location,
        temperatureC = temp,
        feelsLikeC = optDouble("feels_like_c").takeIf { !it.isNaN() },
        humidity = optInt("humidity", -1).takeIf { it >= 0 },
        windKmh = optDouble("wind_kmh").takeIf { !it.isNaN() },
        pressureHpa = optDouble("pressure_hpa").takeIf { !it.isNaN() },
        cloudCover = optInt("cloud_cover", -1).takeIf { it >= 0 },
        precipitationMm = optDouble("precipitation_mm").takeIf { !it.isNaN() },
        isDay = optBoolean("is_day", true),
        condition = optString("condition").ifBlank { "Weather" },
        icon = optString("icon").ifBlank { "cloudy" },
        updatedAt = optString("updated_at"),
        details = optJSONObject("details")?.weatherDetailRows().orEmpty(),
        daily = optJSONObject("details")?.weatherDays().orEmpty(),
        airQualityIndex = optJSONObject("details")?.optInt("us_aqi", -1)?.takeIf { it >= 0 }
    )
}

private fun JSONObject.weatherDays(): List<WeatherDay> {
    val days = optJSONArray("daily") ?: return emptyList()
    return (0 until days.length()).mapNotNull { index ->
        val day = days.optJSONObject(index) ?: return@mapNotNull null
        val date = day.optString("date").takeIf { it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) }
            ?: return@mapNotNull null
        val high = day.optDouble("high_c")
        val low = day.optDouble("low_c")
        if (!high.isFinite() || !low.isFinite()) return@mapNotNull null
        WeatherDay(date, high, low, day.optString("condition"), day.optString("icon"),
            day.optInt("precipitation_chance", -1).takeIf { it in 0..100 }, day.dailyDetailRows())
    }
}

private fun JSONObject.dailyDetailRows(): List<Pair<String, String>> = buildList {
    fun metric(label: String, key: String, format: String) {
        optDouble(key).takeIf { it.isFinite() }?.let { add(label to String.format(format, it)) }
    }
    metric("High", "high_c", "%.1f°C")
    metric("Low", "low_c", "%.1f°C")
    metric("Feels-like high", "feels_high_c", "%.1f°C")
    metric("Feels-like low", "feels_low_c", "%.1f°C")
    metric("Chance of precipitation", "precipitation_chance", "%.0f%%")
    metric("Expected precipitation", "precipitation_mm", "%.1f mm")
    metric("Precipitation duration", "precipitation_hours", "%.1f h")
    metric("Maximum wind speed", "wind_max_kmh", "%.0f km/h")
    metric("Maximum gust", "wind_gust_kmh", "%.0f km/h")
    metric("Wind direction", "wind_direction_deg", "%.0f°")
    metric("Maximum UV index", "uv_index", "%.1f")
    metric("Mean humidity", "humidity", "%.0f%%")
    for (key in listOf("sunrise", "sunset")) {
        val time = optString(key).substringAfter('T', "").take(5)
        if (time.isNotBlank()) add((if (key == "sunrise") "Sunrise" else "Sunset") to time)
    }
    optDouble("sunshine_seconds").takeIf { it.isFinite() }?.let {
        add("Sunshine" to String.format("%.1f h", it / 3600.0))
    }
}

private fun JSONObject.weatherDetailRows(): List<Pair<String, String>> = buildList {
    fun metric(label: String, key: String, format: String) {
        optDouble(key).takeIf { it.isFinite() }?.let { add(label to String.format(format, it)) }
    }
    metric("High today", "high_c", "%.1f°C")
    metric("Low today", "low_c", "%.1f°C")
    metric("Precipitation chance today", "precipitation_chance", "%.0f%%")
    for (key in listOf("sunrise", "sunset")) {
        val time = optString(key).substringAfter('T', "").take(5)
        if (time.isNotBlank()) add((if (key == "sunrise") "Sunrise" else "Sunset") to time)
    }
    metric("Wind direction", "wind_direction_deg", "%.0f°")
    metric("Wind gusts", "wind_gust_kmh", "%.0f km/h")
    metric("Dew point", "dew_point_c", "%.1f°C")
    optDouble("visibility_m").takeIf { it.isFinite() }?.let {
        add("Visibility" to String.format("%.1f km", it / 1000))
    }
}

internal fun JSONObject.homeFeedData(useDynamicTabs: Boolean = false): HomeFeedData =
    HomeFeedData(sections = homeSections(useDynamicTabs))

internal fun JSONObject.homeSections(useDynamicTabs: Boolean = false): List<HomeSection> {
    val tabs = if (useDynamicTabs) {
        optJSONArray("tabs")?.let { array ->
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val uiName = obj.optString("ui_name").trim()
                val internalName = obj.optString("internal_name").trim()
                if (uiName.isNotEmpty() && internalName.isNotEmpty()) HomeTabConfig(uiName, internalName) else null
            }
        }.orEmpty()
    } else {
        emptyList()
    }
    fun entries(key: String, convert: (JSONObject) -> HomeEntry?): List<HomeEntry> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { it ->
            array.optJSONObject(it)?.let(convert)
        }
    }

    fun JSONObject.entry(title: String, details: String): HomeEntry? =
        title.takeIf { it.isNotBlank() }?.let {
            val url = optString("url").takeIf { it.toHttpUriOrNull() != null }
            val image = optString("image").takeIf { it.toHttpUriOrNull() != null }
            HomeEntry(title, details, url, image)
        }

    val wikipedia = HomeEntry("Wikipedia", "", "https://en.wikipedia.org/")
    val world = entries("world_news") {
        it.entry(it.optString("title"), listOf(
            it.optString("source"),
            it.optString("published_at").substringBefore('T').takeIf { date -> date != "null" }.orEmpty()
        ).filter(String::isNotBlank).joinToString(" · "))
    }
    val science = entries("science_news") {
        it.entry(it.optString("title"), listOf(
            it.optString("source"),
            it.optString("published_at").substringBefore('T').takeIf { date -> date != "null" }.orEmpty()
        ).filter(String::isNotBlank).joinToString(" · "))
    }
    val business = entries("business_news") {
        it.entry(it.optString("title"), listOf(
            it.optString("source"),
            it.optString("published_at").substringBefore('T').takeIf { date -> date != "null" }.orEmpty()
        ).filter(String::isNotBlank).joinToString(" · "))
    }
    val tech = entries("news") {
        it.entry(it.optString("title"), "${it.optString("host")} · ${it.optInt("comments")} comments")
    }
    val featured = optJSONObject("featured")?.let {
        it.entry(it.optString("title"), it.optString("description"))
    }
    val events = entries("on_this_day") {
        it.entry(it.optString("text"), it.optString("year"))
    }
    val facts = optJSONArray("did_you_know")?.let { array ->
        (0 until array.length()).map { array.optString(it) }.filter(String::isNotBlank)
            .map { HomeEntry(it, "", null) }
    }.orEmpty()

    if (tabs.isNotEmpty()) {
        return buildList {
            for (tab in tabs) {
                val items = when (tab.internalName) {
                    "news" -> tech
                    "featured" -> listOfNotNull(featured)
                    "on_this_day" -> events
                    "did_you_know" -> facts
                    else -> entries(tab.internalName) {
                        it.entry(it.optString("title"), listOf(
                            it.optString("source"),
                            it.optString("published_at").substringBefore('T').takeIf { date -> date != "null" }.orEmpty()
                        ).filter(String::isNotBlank).joinToString(" · "))
                    }
                }
                if (items.isNotEmpty()) {
                    add(HomeSection(tab.uiName, HomeEntry(tab.uiName, "", null), items))
                }
            }
        }
    }

    return buildList {
        add(HomeSection("News", HomeEntry("BBC News", "", "https://www.bbc.com/news/world"), world.take(8)))
        add(HomeSection("Tech news", HomeEntry("Hacker News", "", "https://news.ycombinator.com/"), tech))
        add(HomeSection("Explore", wikipedia, listOfNotNull(featured)))
        if (events.isNotEmpty()) add(HomeSection("On this day", wikipedia, events))
        if (facts.isNotEmpty()) add(HomeSection("Did you know?", HomeEntry(
            "Wikipedia", "", "https://en.wikipedia.org/wiki/Wikipedia:Recent_additions"
        ), facts))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeHomeScreen(
    sections: List<HomeSection>?,
    weather: WeatherInfo?,
    savedLocation: String,
    weatherUpdating: Boolean,
    weatherError: String?,
    weatherBackoffSeconds: Int,
    openWeatherDetails: (() -> Unit)?,
    weatherLoadingPlaceholder: Boolean,
    backoffSeconds: Int,
    loading: Boolean,
    incognito: Boolean,
    executor: GeckoWebExecutor,
    sessionClient: HomeSessionClient,
    search: (String) -> Unit,
    navigate: (String) -> Unit,
    searchLocations: suspend (String) -> List<WeatherLocationResult>,
    updateWeather: (location: String, label: String?) -> Unit,
    refreshWeather: () -> Unit,
    retry: () -> Unit,
    pullToRefreshEnabled: Boolean = false,
    reloading: Boolean = false,
    onReload: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var editingLocation by remember { mutableStateOf(false) }
    var locationInput by remember(savedLocation) { mutableStateOf("") }
    var locationResults by remember { mutableStateOf<List<WeatherLocationResult>>(emptyList()) }
    var searchingLocations by remember { mutableStateOf(false) }
    val submit = { query.trim().takeIf(String::isNotEmpty)?.let(search); Unit }

    LaunchedEffect(editingLocation, locationInput) {
        if (!editingLocation) return@LaunchedEffect
        val trimmed = locationInput.trim()
        if (trimmed.length < 2) {
            locationResults = emptyList()
            searchingLocations = false
            return@LaunchedEffect
        }
        searchingLocations = true
        delay(350)
        locationResults = runCatching { searchLocations(trimmed) }.getOrDefault(emptyList())
        searchingLocations = false
    }

    @OptIn(ExperimentalMaterial3Api::class)
    val feedContent: @Composable () -> Unit = {
        LazyColumn(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "search", contentType = "search") {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.ic_browser), "BrowserEngine icon", Modifier.size(96.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("BrowserEngine", style = MaterialTheme.typography.headlineLarge)
                    if (incognito) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Incognito Mode",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Search Google", maxLines = 1) },
                            shape = MaterialTheme.shapes.extraLarge,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submit() })
                        )
                        Button(onClick = submit, enabled = query.isNotBlank()) { Text("Search") }
                    }
                }
            }
            item(key = "weather", contentType = "weather") {
                WeatherCard(
                    weather = weather,
                    loading = weatherLoadingPlaceholder && (loading || weatherUpdating),
                    updating = weatherUpdating,
                    error = weatherError,
                    backoffSeconds = weatherBackoffSeconds,
                    onDetails = openWeatherDetails.takeIf { weather != null },
                    onRefresh = refreshWeather,
                    onEdit = {
                        locationInput = weather?.location ?: ""
                        locationResults = emptyList()
                        editingLocation = true
                    }
                )
            }
            item(key = "pinned_sites", contentType = "pinned_sites") {
                PinnedSitesGrid(
                    onOpenUrl = navigate,
                    executor = executor
                )
            }
            if (loading && sections == null) {
                item(key = "loading", contentType = "loading") {
                    if (backoffSeconds > 0) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                "Loading, Waiting ${backoffSeconds}s...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                    }
                }
            }
            if (!loading && sections == null) {
                item(key = "error", contentType = "error") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Couldn't load the news.", Modifier.weight(1f))
                        TextButton(onClick = retry) { Text("Try again") }
                    }
                }
            }
            sections.orEmpty().forEach { section ->
                item(key = "header:${section.title}", contentType = "section header") {
                    Text(
                        section.title,
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                if (section.entries.isEmpty()) {
                    item(key = "empty:${section.title}", contentType = "empty section") { Text("No stories available.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                itemsIndexed(
                    items = section.entries,
                    key = { index, _ -> "story:${section.title}:$index" },
                    contentType = { _, entry -> if (entry.url == null) "plain story" else "linked story" }
                ) { _, entry ->
                    HomeStoryCard(entry, executor, sessionClient, navigate)
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    val homePullState = rememberPullToRefreshState()
    Box(
        Modifier.fillMaxSize().pullToRefresh(
            isRefreshing = reloading,
            state = homePullState,
            enabled = pullToRefreshEnabled && !loading && backoffSeconds <= 0,
            onRefresh = onReload
        ),
        contentAlignment = Alignment.TopCenter
    ) {
        feedContent()
        if (pullToRefreshEnabled) {
            PullToRefreshDefaults.Indicator(
                state = homePullState,
                isRefreshing = reloading,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    }

    if (editingLocation) {
        AlertDialog(
            onDismissRequest = { editingLocation = false },
            title = { Text("Weather location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = locationInput,
                        onValueChange = { locationInput = it },
                        singleLine = true,
                        placeholder = { Text("Search city (e.g. Sao Paulo)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (searchingLocations) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    if (locationResults.isNotEmpty()) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                            itemsIndexed(locationResults, key = { idx, item -> "${item.coords}:$idx" }) { _, result ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable {
                                            editingLocation = false
                                            updateWeather(result.coords, result.display)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(result.display, style = MaterialTheme.typography.bodyMedium)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = locationInput.isNotBlank(),
                    onClick = {
                        val target = locationInput.trim()
                        editingLocation = false
                        updateWeather(target, null)
                    }
                ) { Text("Use text") }
            },
            dismissButton = {
                TextButton(onClick = { editingLocation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun weatherAppearance(weather: WeatherInfo?): Triple<Color, Color, androidx.compose.ui.graphics.vector.ImageVector> {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return when (weather?.icon) {
        "clear" -> if (weather.isDay) {
            Triple(
                if (isDark) Color(0xFF332600) else Color(0xFFFFF4D1),
                if (isDark) Color(0xFFFFCA28) else Color(0xFFE68900),
                Icons.Default.WbSunny
            )
        } else {
            Triple(
                if (isDark) Color(0xFF171E38) else Color(0xFFE5EBFF),
                if (isDark) Color(0xFF9FB4FF) else Color(0xFF3451B2),
                Icons.Default.NightsStay
            )
        }
        "rain" -> Triple(
            if (isDark) Color(0xFF102536) else Color(0xFFDDF0FF),
            if (isDark) Color(0xFF4FC3F7) else Color(0xFF0277BD),
            Icons.Default.WaterDrop
        )
        "storm" -> Triple(
            if (isDark) Color(0xFF261838) else Color(0xFFEDE2FF),
            if (isDark) Color(0xFFCE93D8) else Color(0xFF6A1B9A),
            Icons.Default.Thunderstorm
        )
        "snow" -> Triple(
            if (isDark) Color(0xFF172C38) else Color(0xFFE6F7FF),
            if (isDark) Color(0xFF81D4FA) else Color(0xFF0288D1),
            Icons.Default.AcUnit
        )
        "fog" -> Triple(
            if (isDark) Color(0xFF23262B) else Color(0xFFECEFF1),
            if (isDark) Color(0xFFB0BEC5) else Color(0xFF546E7A),
            Icons.Default.Dehaze
        )
        "cloudy" -> Triple(
            if (isDark) Color(0xFF1C242E) else Color(0xFFE6EEF5),
            if (isDark) Color(0xFF90CAF9) else Color(0xFF1976D2),
            Icons.Default.Cloud
        )
        else -> Triple(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Default.Cloud
        )
    }

}

@Composable
internal fun WeatherDetailsScreen(
    weather: WeatherInfo?,
    updating: Boolean,
    backoffSeconds: Int,
    error: String?,
    refresh: () -> Unit
) {
    var entered by remember { mutableStateOf(false) }
    val entrance by animateFloatAsState(if (entered) 1f else 0f, tween(320), label = "Weather entrance")
    LaunchedEffect(Unit) { entered = true }
    var selectedDate by rememberSaveable(weather?.location) { mutableStateOf<String?>(null) }
    val days = weather?.daily.orEmpty()
    val selectedDay = days.firstOrNull { it.date == selectedDate } ?: days.firstOrNull()
    val isToday = selectedDay == days.firstOrNull()
    val sky = if (isToday || selectedDay == null) weather
        else weather?.copy(icon = selectedDay.icon, isDay = true)
    val (_, _, icon) = weatherAppearance(sky)
    val metrics = if (!isToday && selectedDay != null) selectedDay.details else weather?.let { info ->
        buildList {
            info.precipitationMm?.let { add("Current precipitation" to String.format("%.1f mm", it)) }
            info.windKmh?.let { add("Wind speed" to String.format("%.0f km/h", it)) }
            info.humidity?.let { add("Humidity" to "$it%") }
            info.pressureHpa?.let { add("Pressure" to String.format("%.0f hPa", it)) }
            info.cloudCover?.let { add("Cloud cover" to "$it%") }
            addAll(info.details.filter { (label, _) -> label != "High today" && label != "Low today" })
            selectedDay?.details.orEmpty().forEach { row ->
                if (row.first != "High" && row.first != "Low" && none { it.first == row.first }) add(row)
            }
        }
    }.orEmpty()
    val highLow = if (selectedDay != null) String.format("High %.0f°C  ·  Low %.0f°C", selectedDay.highC, selectedDay.lowC)
        else weather?.details.orEmpty().mapNotNull { (label, value) ->
        when (label) {
            "High today" -> "High $value"
            "Low today" -> "Low $value"
            else -> null
        }
    }.joinToString("  ·  ")
    val foreground = Color(0xFFF5F8FF)
    val secondary = foreground.copy(alpha = 0.82f)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        WeatherBackdrop(sky, Modifier.matchParentSize())
        LazyVerticalGrid(
            columns = GridCells.Adaptive(146.dp),
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize().graphicsLayer {
                alpha = entrance
                translationY = (1f - entrance) * 20.dp.toPx()
            },
            contentPadding = PaddingValues(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.size(48.dp))
                        Text(
                            weather?.location ?: "Weather",
                            Modifier.weight(1f),
                            color = foreground,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        FilledTonalIconButton(
                            onClick = refresh,
                            enabled = !updating,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.17f),
                                contentColor = foreground
                            )
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh weather")
                        }
                    }
                    if (weather != null) {
                        if (!isToday && selectedDay != null) {
                            Text(selectedDay.date, color = secondary, style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            AnimatedContent(
                                targetState = kotlin.math.round(if (isToday) weather.temperatureC
                                    else selectedDay?.highC ?: weather.temperatureC).toInt(),
                                transitionSpec = {
                                    val direction = if (targetState >= initialState) 1 else -1
                                    (slideInVertically(tween(230)) { it * direction / 2 } + fadeIn(tween(180))) togetherWith
                                        (slideOutVertically(tween(230)) { -it * direction / 2 } + fadeOut(tween(130)))
                                },
                                label = "Forecast temperature"
                            ) { temperature ->
                                Text(
                                    "$temperature°",
                                    color = foreground,
                                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 84.sp, lineHeight = 92.sp)
                                )
                            }
                            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(56.dp))
                        }
                        Text(
                            if (isToday) weather.condition else selectedDay?.condition.orEmpty(),
                            color = foreground,
                            style = MaterialTheme.typography.titleLarge
                        )
                        if (highLow.isNotEmpty()) Text(highLow, color = secondary, style = MaterialTheme.typography.bodyLarge)
                        if (isToday) weather.feelsLikeC?.let {
                            Text(String.format("Feels like %.1f°C", it), color = secondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (updating) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp), color = foreground)
                        Text(if (backoffSeconds > 0) "Waiting ${backoffSeconds}s…" else "Loading weather…", color = foreground)
                    }
                    error?.let { WeatherReloadRow(it, Color(0xFFFFDAD6), refresh) }
                }
            }
            if (days.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    WeatherForecast(days, selectedDay?.date, foreground, secondary) { day ->
                        selectedDate = day.date
                    }
                }
            }
            val sunrise = metrics.firstOrNull { it.first == "Sunrise" }?.second
            val sunset = metrics.firstOrNull { it.first == "Sunset" }?.second
            if (sunrise != null && sunset != null) {
                item(key = "solar") { SolarWeatherCard(sunrise, sunset, foreground) }
            }
            if (isToday && weather != null) {
                item(key = "air-quality") { AirQualityCard(weather.airQualityIndex, foreground) }
            }
            val otherMetrics = if (sunrise != null && sunset != null) {
                metrics.filterNot { it.first == "Sunrise" || it.first == "Sunset" }
            } else metrics
            items(otherMetrics, key = { it.first }) { (label, value) ->
                val icon = when {
                    label.contains("wind", true) -> Icons.Default.Air
                    label.contains("pressure", true) -> Icons.Default.Speed
                    label.contains("visibility", true) -> Icons.Default.Visibility
                    label.contains("precipitation", true) || label.contains("humidity", true) -> Icons.Default.WaterDrop
                    label.contains("sun", true) || label.contains("UV", true) -> Icons.Default.WbSunny
                    label.contains("cloud", true) -> Icons.Default.Cloud
                    else -> Icons.Default.Thermostat
                }
                WeatherDetailPanel(label, icon, foreground) {
                    val humidity = if (label == "Humidity" || label == "Mean humidity") {
                        value.removeSuffix("%").replace(',', '.').toFloatOrNull()
                    } else null
                    val pressure = if (label == "Pressure") weather?.pressureHpa else null
                    Box(Modifier.fillMaxWidth().height(86.dp), contentAlignment = Alignment.Center) {
                        if (humidity != null) {
                            Canvas(Modifier.matchParentSize()) {
                                val waterline = size.height * (0.82f - 0.64f * (humidity / 100f).coerceIn(0f, 1f))
                                val wave = Path().apply {
                                    moveTo(0f, waterline)
                                    quadraticTo(size.width * 0.25f, waterline - 9.dp.toPx(), size.width * 0.50f, waterline)
                                    quadraticTo(size.width * 0.75f, waterline + 9.dp.toPx(), size.width, waterline)
                                    lineTo(size.width, size.height)
                                    lineTo(0f, size.height)
                                    close()
                                }
                                drawPath(wave, Brush.verticalGradient(listOf(Color(0xFF69BEDA), Color(0xFF264C72)),
                                    startY = waterline, endY = size.height), alpha = 0.58f)
                            }
                        }
                        if (pressure != null) {
                            Canvas(Modifier.size(86.dp)) {
                                val inset = 5.dp.toPx()
                                val dial = Size(size.width - inset * 2, size.height - inset * 2)
                                val stroke = Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                val fraction = ((pressure - 850.0) / 230.0).coerceIn(0.0, 1.0).toFloat()
                                drawArc(Color.White.copy(alpha = 0.15f), 145f, 250f, false, Offset(inset, inset), dial, style = stroke)
                                drawArc(Color(0xFF80CFE9), 145f, 250f * fraction, false, Offset(inset, inset), dial, style = stroke)
                            }
                        }
                        AnimatedContent(value, transitionSpec = { fadeIn(tween(190)) togetherWith fadeOut(tween(110)) },
                            label = "Weather metric") { metric ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(metric.substringBefore(' '), color = foreground,
                                    style = if (pressure != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium)
                                val unit = metric.substringAfter(' ', "")
                                if (unit.isNotEmpty()) Text(unit, color = secondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherDetailPanel(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, foreground: Color,
    content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        Modifier.border(1.dp, Color.White.copy(alpha = 0.15f), shape),
        shape = shape,
        color = Color(0xFF101D31).copy(alpha = 0.85f)
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, null, tint = Color(0xFFB9E3F6), modifier = Modifier.size(18.dp))
                Text(title, color = foreground, style = MaterialTheme.typography.labelLarge)
            }
            content()
        }
    }
}

@Composable
private fun SolarWeatherCard(sunrise: String, sunset: String, foreground: Color) {
    fun minuteOfDay(value: String): Int? {
        val hour = value.substringBefore(':').toIntOrNull() ?: return null
        val minute = value.substringAfter(':').toIntOrNull() ?: return null
        return (hour * 60 + minute).takeIf { hour in 0..23 && minute in 0..59 }
    }
    val rise = minuteOfDay(sunrise)
    val set = minuteOfDay(sunset)
    Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF18212E)) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(Icons.Default.WbSunny, null, tint = Color(0xFFFFD48B), modifier = Modifier.size(17.dp))
                Text("Sunrise & Sunset", color = foreground, style = MaterialTheme.typography.labelLarge)
            }
            Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                val horizon = size.height * 0.57f
                val bottom = size.height
                if (rise != null && set != null && set > rise) {
                    val left = size.width * rise / 1440f
                    val right = size.width * set / 1440f
                    val controlY = size.height * 0.03f
                    val silhouette = Path().apply {
                        moveTo(0f, bottom)
                        quadraticTo(left * 0.5f, bottom, left, horizon)
                        cubicTo(left + (right - left) * 0.24f, controlY,
                            right - (right - left) * 0.24f, controlY, right, horizon)
                        quadraticTo((right + size.width) * 0.5f, bottom, size.width, bottom)
                        close()
                    }
                    drawPath(silhouette, Color(0xFF454B52))
                    val daylight = Path().apply {
                        moveTo(left, horizon)
                        cubicTo(left + (right - left) * 0.24f, controlY,
                            right - (right - left) * 0.24f, controlY, right, horizon)
                        close()
                    }
                    drawPath(daylight, Color(0xFFFFDBA0))
                    val sun = Offset((left + right) / 2f, horizon * 0.25f + controlY * 0.75f)
                    drawCircle(Color(0xFFFFE9BA), 5.dp.toPx(), sun)
                    drawCircle(Color(0xFFFFD185).copy(alpha = 0.55f), 9.dp.toPx(), sun, style = Stroke(1.dp.toPx()))
                }
                drawLine(Color(0xFF7D8792), Offset(0f, horizon), Offset(size.width, horizon), 1.dp.toPx())
            }
            Column(
                Modifier.fillMaxWidth().background(Color(0xFF454B52)).padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.WbSunny, contentDescription = "Sunrise", tint = Color(0xFFFFD580),
                        modifier = Modifier.size(15.dp))
                    Text(sunrise, color = foreground, style = MaterialTheme.typography.labelLarge)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.NightsStay, contentDescription = "Sunset", tint = Color(0xFFBECEFC),
                        modifier = Modifier.size(15.dp))
                    Text(sunset, color = foreground, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AirQualityCard(index: Int?, foreground: Color) {
    WeatherDetailPanel("Air Quality", Icons.Default.Air, foreground) {
        if (index == null) {
            Text("Unavailable", color = foreground, style = MaterialTheme.typography.bodyMedium)
            return@WeatherDetailPanel
        }
        val thresholds = listOf(0, 50, 100, 150, 200, 300, 500)
        val colors = listOf(Color(0xFF71D69A), Color(0xFFFFD86A), Color(0xFFFFA25C),
            Color(0xFFF36B73), Color(0xFFC591EF), Color(0xFFA95776))
        val band = thresholds.drop(1).indexOfFirst { index <= it }.let { if (it < 0) colors.lastIndex else it }
        val category = listOf("Good", "Moderate", "Unhealthy for sensitive groups", "Unhealthy",
            "Very unhealthy", "Hazardous")[band]
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(index.toString(), color = foreground, style = MaterialTheme.typography.headlineLarge)
            Text("US AQI", color = foreground.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
        }
        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
            val width = size.width / colors.size
            colors.forEachIndexed { i, color ->
                drawRect(color, Offset(i * width, 3.dp.toPx()), Size(width, 6.dp.toPx()))
            }
            val fraction = ((index - thresholds[band]).toFloat() /
                (thresholds[band + 1] - thresholds[band])).coerceIn(0f, 1f)
            drawCircle(Color.White, 4.dp.toPx(),
                Offset(((band + fraction) * width).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx()), center.y))
        }
        Text(category, color = foreground, style = MaterialTheme.typography.bodySmall)
        Text("CAMS · Open-Meteo", color = foreground.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun WeatherForecast(
    days: List<WeatherDay>,
    selectedDate: String?,
    foreground: Color,
    secondary: Color,
    onDaySelected: (WeatherDay) -> Unit
) {
    val dateFormat = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US) }
    val dayFormat = remember { java.text.SimpleDateFormat("EEE", java.util.Locale.ENGLISH) }
    val shape = RoundedCornerShape(24.dp)
    Surface(
        Modifier.border(1.dp, Color.White.copy(alpha = 0.17f), shape),
        shape = shape,
        color = Color(0xFF122537).copy(alpha = 0.76f)
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CalendarToday, contentDescription = null, tint = Color(0xFFB9E3F6), modifier = Modifier.size(18.dp))
                Text("${days.size}-day forecast", color = foreground, style = MaterialTheme.typography.titleMedium)
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                days.forEachIndexed { index, day ->
                    val label = if (index == 0) "Today" else
                        runCatching { dateFormat.parse(day.date)?.let(dayFormat::format) }.getOrNull() ?: day.date
                    val icon = when (day.icon) {
                        "clear" -> Icons.Default.WbSunny
                        "rain" -> Icons.Default.WaterDrop
                        "storm" -> Icons.Default.Thunderstorm
                        "snow" -> Icons.Default.AcUnit
                        "fog" -> Icons.Default.Dehaze
                        else -> Icons.Default.Cloud
                    }
                    Surface(
                        onClick = { onDaySelected(day) },
                        color = Color.White.copy(alpha = if (selectedDate == day.date) 0.22f else 0.08f),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(
                            Modifier.width(76.dp).padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(label, color = foreground, style = MaterialTheme.typography.labelMedium)
                            Icon(icon, contentDescription = day.condition, tint = if (day.icon == "clear") Color(0xFFFFD080) else foreground)
                            Text(String.format("%.0f°", day.highC), color = foreground)
                            Text(String.format("%.0f°", day.lowC), color = secondary)
                            day.precipitationChance?.let {
                                Text("$it%", color = Color(0xFFA9D9FC), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherBackdrop(weather: WeatherInfo?, modifier: Modifier) {
    val condition = weather?.icon
    val night = weather?.isDay == false
    val (top, bottom, glow) = when {
        condition == "storm" -> Triple(Color(0xFF423B67), Color(0xFF141426), Color(0xFFAF7DE3))
        condition == "rain" -> Triple(Color(0xFF315773), Color(0xFF111C2D), Color(0xFF6AAAC8))
        condition == "snow" || condition == "fog" -> Triple(Color(0xFF526D86), Color(0xFF192737), Color(0xFFB2D4E9))
        night -> Triple(Color(0xFF252A63), Color(0xFF171D43), Color(0xFF9EA8F2))
        condition == "clear" -> Triple(Color(0xFF22649B), Color(0xFF142840), Color(0xFFFFC776))
        else -> Triple(Color(0xFF3F607A), Color(0xFF182438), Color(0xFFACCDE5))
    }
    val motion = rememberInfiniteTransition(label = "Weather sky")
    val phase by motion.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 18_000, easing = LinearEasing)),
        label = "Sky phase"
    )
    val topGlowColors = remember(glow) { listOf(glow.copy(alpha = 0.42f), Color.Transparent) }
    val horizonGlowColors = remember(glow) { listOf(glow.copy(alpha = 0.22f), Color.Transparent) }
    Box(modifier.background(Brush.verticalGradient(listOf(top, bottom)))) {
        Canvas(Modifier.matchParentSize().blur(24.dp)) {
            val wave = kotlin.math.sin(phase * 2 * kotlin.math.PI).toFloat()
            val center = Offset(size.width * (0.70f + wave * 0.11f), size.height * 0.22f)
            val radius = size.width * 0.72f
            drawCircle(
                brush = Brush.radialGradient(topGlowColors, center, radius),
                radius = radius,
                center = center
            )
            val horizon = Offset(size.width * (0.22f - wave * 0.11f), size.height * 0.70f)
            drawCircle(
                brush = Brush.radialGradient(horizonGlowColors, horizon, radius),
                radius = radius,
                center = horizon
            )
        }
        Canvas(Modifier.matchParentSize()) {
            val time = phase
            if (condition == "rain" || condition == "storm") {
                repeat(26) { index ->
                    val y = ((index * 23 % 100) / 100f + time * (4 + index % 3)) % 1f
                    val x = ((index * 37 % 100) / 100f + 1f - y * 0.20f) % 1f
                    val start = Offset(size.width * x, size.height * y)
                    drawLine(glow.copy(alpha = 0.30f), start, start + Offset(-5.dp.toPx(), 14.dp.toPx()), 1.dp.toPx())
                }
            } else if (night || condition == "snow") {
                repeat(30) { index ->
                    val x = (index * 37 % 100) / 100f
                    val initialY = (index * 23 % 100) / 100f
                    val y = if (condition == "snow") (initialY + time) % 1f else initialY
                    val pulse = kotlin.math.sin((time + x) * 4 * kotlin.math.PI).toFloat()
                    drawCircle(
                        foregroundSparkle.copy(alpha = 0.35f + pulse * 0.20f),
                        (1 + index % 3).dp.toPx() / 2,
                        Offset(size.width * x, size.height * y)
                    )
                }
            }
        }
    }
}

private val foregroundSparkle = Color(0x88E5F2FF)

@Composable
private fun WeatherCard(
    weather: WeatherInfo?,
    loading: Boolean,
    updating: Boolean,
    error: String?,
    backoffSeconds: Int,
    onDetails: (() -> Unit)?,
    onRefresh: () -> Unit,
    onEdit: () -> Unit
) {
    val (bgColor, accentColor, icon) = weatherAppearance(weather)

    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        if (weather == null) {
            val showLoading = loading && error == null
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(36.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (showLoading) "Loading..." else "Weather",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        when {
                            backoffSeconds > 0 -> "Waiting ${backoffSeconds}s…"
                            showLoading -> "Loading Weather, Please Wait"
                            error != null -> error
                            else -> "Set your city to view local weather."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (updating || showLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else {
                    if (error != null) {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload weather")
                        }
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Set weather location")
                    }
                }
            }
        } else {
            val detailsClick = if (onDetails == null) Modifier else Modifier.clickable(onClick = onDetails)
            Column(Modifier.fillMaxWidth().then(detailsClick).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(44.dp))
                    Column(Modifier.weight(1f)) {
                        Text(weather.location, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${String.format("%.1f", weather.temperatureC)}°C", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    }
                    if (updating) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else {
                        Row {
                            IconButton(onClick = onRefresh) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh weather")
                            }
                            IconButton(onClick = onEdit) {
                                Icon(Icons.Default.Edit, contentDescription = "Change weather location")
                            }
                        }
                    }
                }
                val summary = buildList {
                    add(weather.condition)
                    weather.feelsLikeC?.let { add("Feels like ${String.format("%.1f", it)}°C") }
                }.joinToString(" · ")
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    weather.humidity?.let { WeatherStat("Humidity", "$it%") }
                    weather.windKmh?.let { WeatherStat("Wind", "${String.format("%.0f", it)} km/h") }
                    weather.pressureHpa?.let { WeatherStat("Pressure", "${String.format("%.0f", it)} hPa") }
                    weather.cloudCover?.let { WeatherStat("Clouds", "$it%") }
                }
                if (backoffSeconds > 0) {
                    Text("Waiting ${backoffSeconds}s…", style = MaterialTheme.typography.bodySmall)
                }
                if (error != null) {
                    WeatherReloadRow(error, MaterialTheme.colorScheme.error, onRefresh)
                }
            }
        }
    }
}

@Composable
private fun WeatherReloadRow(message: String, color: Color, onReload: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = color)
        IconButton(onClick = onReload) {
            Icon(Icons.Default.Refresh, contentDescription = "Reload weather", tint = color)
        }
    }
}

@Composable
private fun WeatherStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun HomeStoryCard(entry: HomeEntry, executor: GeckoWebExecutor, sessionClient: HomeSessionClient, navigate: (String) -> Unit) {
    val (thumbnail, imageLoading) = rememberRemoteImageState(entry.imageUrl, executor, sessionClient)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                if (entry.details.isNotBlank()) {
                    Text(
                        entry.details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (entry.imageUrl != null) {
                Box(
                    Modifier.size(64.dp).clip(MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbnail != null) {
                        Image(
                            bitmap = thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (imageLoading) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
            }
        }
    }
    val url = entry.url
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    if (url != null) Card(onClick = { navigate(url) }, modifier = Modifier.fillMaxWidth(), colors = colors, content = { content() })
    else Card(modifier = Modifier.fillMaxWidth(), colors = colors, content = { content() })
}

@Composable
private fun rememberRemoteImageState(
    url: String?,
    executor: GeckoWebExecutor,
    sessionClient: HomeSessionClient
): Pair<ImageBitmap?, Boolean> {
    if (url == null) return null to false
    var image by remember(url) { mutableStateOf(HomeImageLoader.cached(url)) }
    var loading by remember(url) { mutableStateOf(image == null) }
    LaunchedEffect(url) {
        if (image == null) {
            loading = true
            try {
                image = HomeImageLoader.load(executor, url, sessionClient)
            } finally {
                loading = false
            }
        }
    }
    return image to loading
}

@Composable
internal fun SiteFavicon(bitmap: ImageBitmap, description: String?, modifier: Modifier) {
    val opaqueBorder by produceState(false, bitmap) {
        value = withContext(Dispatchers.Default) {
            val pixels = bitmap.toPixelMap()
            (0 until pixels.width).all { x ->
                pixels[x, 0].alpha == 1f && pixels[x, pixels.height - 1].alpha == 1f
            } && (0 until pixels.height).all { y ->
                pixels[0, y].alpha == 1f && pixels[pixels.width - 1, y].alpha == 1f
            }
        }
    }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val ratio = bitmap.width.toFloat() / bitmap.height
        val width = minOf(maxWidth, maxHeight * ratio)
        val height = width / ratio
        val icon = Modifier.size(width, height)
        Image(
            bitmap = bitmap,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = if (opaqueBorder) icon.clip(RoundedCornerShape(percent = 18)) else icon
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedSitesGrid(
    onOpenUrl: (String) -> Unit,
    executor: GeckoWebExecutor
) {
    val context = LocalContext.current.applicationContext
    var sites by remember { mutableStateOf(cachedPinnedSites ?: emptyList()) }
    LaunchedEffect(Unit) {
        if (cachedPinnedSites == null) {
            val loaded = withContext(Dispatchers.IO) { loadPinnedSites(context) }
            cachedPinnedSites = loaded
            sites = loaded
        }
    }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var holdingShortcut by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    val shortcutScroll = rememberScrollState()
    val shortcutScope = rememberCoroutineScope()
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var dropIndex by remember { mutableStateOf<Int?>(null) }
    var settlingShortcut by remember { mutableStateOf(false) }
    var initialScroll by remember { mutableIntStateOf(0) }

    var edgePull by remember { mutableFloatStateOf(0f) }
    val pullLimit = with(LocalDensity.current) { 56.dp.toPx() }
    val edgeScroll = remember(shortcutScroll, pullLimit) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag || edgePull * available.x >= 0f) return Offset.Zero
                val delta = available.x.coerceIn(-kotlin.math.abs(edgePull), kotlin.math.abs(edgePull))
                edgePull += delta
                return Offset(delta, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag || available.x == 0f) return Offset.Zero
                edgePull = (edgePull + available.x).coerceIn(-pullLimit * 4f, pullLimit * 4f)
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (edgePull == 0f) return Velocity.Zero
                animate(edgePull, 0f, animationSpec = spring()) { value, _ -> edgePull = value }
                return Velocity(available.x, 0f)
            }
        }
    }

    fun moveShortcut(from: Int, to: Int) {
        if (from !in sites.indices || to !in sites.indices) return
        val ordered = sites.toMutableList().apply { add(to, removeAt(from)) }
        sites = ordered
        savePinnedSites(context, ordered)
        menuIndex = null
    }

    BoxWithConstraints(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 8.dp)
    ) {
        val gap = 8.dp
        val tileWidth = ((maxWidth - 24.dp) / 4).coerceAtLeast(72.dp)
        val stridePx = with(LocalDensity.current) { (tileWidth + gap).toPx() }
        val viewportPx = with(LocalDensity.current) { maxWidth.toPx() }
        val logicalDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
        val scrollStep = with(LocalDensity.current) { 7.dp.toPx() }
        fun dragTranslation(from: Int): Float {
            val logicalOffset = dragX * logicalDirection + (shortcutScroll.value - initialScroll)
            return logicalOffset.coerceIn(-from * stridePx, (sites.lastIndex - from) * stridePx) * logicalDirection
        }

        fun targetFor(from: Int) = (from + kotlin.math.round(dragTranslation(from) * logicalDirection / stridePx).toInt())
            .coerceIn(sites.indices)

        fun finishDrag(from: Int, to: Int) {
            dropIndex = to
            settlingShortcut = true
            shortcutScope.launch {
                val scrollOffset = (shortcutScroll.value - initialScroll) * logicalDirection
                val startX = dragTranslation(from) - scrollOffset
                val targetX = (to - from) * stridePx * logicalDirection - scrollOffset
                animate(startX, targetX, animationSpec = tween(180)) { value, _ -> dragX = value }
                if (from != to) moveShortcut(from, to)
                dragX = 0f
                dropIndex = null
                draggingIndex = null
                settlingShortcut = false
            }
        }

        LaunchedEffect(draggingIndex, settlingShortcut, viewportPx) {
            val from = draggingIndex ?: return@LaunchedEffect
            if (settlingShortcut) return@LaunchedEffect
            while (true) {
                withFrameNanos { }
                val center = from * stridePx + stridePx / 2 + dragX * logicalDirection - initialScroll
                val edge = stridePx * 0.7f
                when {
                    center < edge && shortcutScroll.canScrollBackward -> shortcutScroll.scrollBy(-scrollStep)
                    center > viewportPx - edge && shortcutScroll.canScrollForward -> shortcutScroll.scrollBy(scrollStep)
                }
                dropIndex = targetFor(from)
            }
        }

        val items = sites.mapIndexed { idx, site -> idx to site } + listOf(-1 to null)
        CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .nestedScroll(edgeScroll)
                    .horizontalScroll(shortcutScroll)
                    .graphicsLayer {
                        translationX = edgePull / (2f + kotlin.math.abs(edgePull) / pullLimit)
                    },
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                for ((idx, site) in items) {
                    if (site == null) {
                        Column(
                            modifier = Modifier
                                .width(tileWidth)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showAddDialog = true }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("+", style = MaterialTheme.typography.titleLarge)
                                }
                            }
                            Text(
                                "Add shortcut",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        val isMenuOpen = menuIndex == idx
                        val dragging = draggingIndex == idx
                        val scale by animateFloatAsState(
                            if (dragging && !settlingShortcut) 0.8f else if (isMenuOpen) 0.92f else 1f,
                            animationSpec = tween(170),
                            label = "shortcut_scale"
                        )
                        val from = draggingIndex
                        val to = dropIndex
                        val shift = when {
                            from == null || to == null -> 0f
                            idx > from && idx <= to -> -stridePx * logicalDirection
                            idx < from && idx >= to -> stridePx * logicalDirection
                            else -> 0f
                        }
                        val neighborShift by key(site, idx) {
                            animateFloatAsState(shift, animationSpec = tween(150), label = "shortcut_slot")
                        }
                        val history = remember(context) { BrowserHistory.get(context) }
                        val favicon = history.iconFor(site.first)
                        LaunchedEffect(site.first, executor) { history.ensureFavicon(site.first, executor) }
                        Box(modifier = Modifier.width(tileWidth).zIndex(if (dragging) 1f else 0f)) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(sites, idx, stridePx, viewportPx, logicalDirection) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                if (!settlingShortcut) {
                                                    holdingShortcut = true
                                                    menuIndex = idx
                                                    dragX = 0f
                                                    initialScroll = shortcutScroll.value
                                                }
                                            },
                                            onDrag = { change, movement ->
                                                change.consume()
                                                if (!settlingShortcut) {
                                                    dragX += movement.x
                                                    if (draggingIndex == null && kotlin.math.abs(dragX) >= viewConfiguration.touchSlop) {
                                                        draggingIndex = idx
                                                        menuIndex = null
                                                    }
                                                    if (draggingIndex == idx) dropIndex = targetFor(idx)
                                                }
                                            },
                                            onDragEnd = {
                                                holdingShortcut = false
                                                if (draggingIndex == idx && !settlingShortcut) {
                                                    finishDrag(idx, targetFor(idx))
                                                }
                                            },
                                            onDragCancel = {
                                                holdingShortcut = false
                                                menuIndex = null
                                                if (draggingIndex == idx && !settlingShortcut) finishDrag(idx, idx)
                                            }
                                        )
                                    }
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                        translationX = if (dragging) dragTranslation(idx) else neighborShift
                                    }
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onOpenUrl(site.first) }
                                    .semantics {
                                        onLongClick(label = "Shortcut options") { menuIndex = idx; true }
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(48.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (favicon != null) {
                                            SiteFavicon(favicon, site.second, Modifier.size(28.dp))
                                        } else {
                                            Text(
                                                site.second.firstOrNull()?.uppercase() ?: "?",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                                Text(
                                    site.second,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            DropdownMenu(
                                expanded = isMenuOpen,
                                onDismissRequest = { menuIndex = null },
                                properties = PopupProperties(
                                    focusable = !holdingShortcut,
                                    dismissOnClickOutside = !holdingShortcut
                                )
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit shortcut") },
                                    onClick = {
                                        menuIndex = null
                                        editingIndex = idx
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove") },
                                    onClick = {
                                        menuIndex = null
                                        val updated = sites.toMutableList().apply { removeAt(idx) }
                                        sites = updated
                                        savePinnedSites(context, updated)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingIndex != null) {
        val current = editingIndex?.let { sites.getOrNull(it) }
        var nameInput by remember(editingIndex, showAddDialog) { mutableStateOf(current?.second.orEmpty()) }
        var urlInput by remember(editingIndex, showAddDialog) { mutableStateOf(current?.first.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingIndex = null
            },
            title = { Text(if (current == null) "Add shortcut" else "Edit shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text("URL") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmedUrl = urlInput.trim().let {
                        if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
                    }
                    val trimmedName = nameInput.trim().ifEmpty { trimmedUrl }
                    if (urlInput.isNotBlank()) {
                        val updated = sites.toMutableList()
                        val idx = editingIndex
                        if (idx != null && idx in updated.indices) {
                            updated[idx] = trimmedUrl to trimmedName
                        } else {
                            updated.add(trimmedUrl to trimmedName)
                        }
                        sites = updated
                        savePinnedSites(context, updated)
                    }
                    showAddDialog = false
                    editingIndex = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingIndex = null
                }) { Text("Cancel") }
            }
        )
    }
}

private var cachedPinnedSites: List<Pair<String, String>>? = null

private fun loadPinnedSites(context: Context): List<Pair<String, String>> {
    val raw = AppPrefs.get(context, "pinned_sites").getString("items", null) ?: return emptyList()
    val array = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return emptyList()
    return (0 until array.length()).mapNotNull { idx ->
        val obj = array.optJSONObject(idx) ?: return@mapNotNull null
        val url = obj.optString("url").trim()
        val name = obj.optString("name").trim()
        if (url.isNotEmpty() && name.isNotEmpty()) url to name else null
    }.also { cachedPinnedSites = it }
}

private fun savePinnedSites(context: Context, sites: List<Pair<String, String>>) {
    cachedPinnedSites = sites
    val array = org.json.JSONArray()
    for ((url, name) in sites) {
        array.put(JSONObject().put("url", url).put("name", name))
    }
    AppPrefs.get(context, "pinned_sites").edit().putString("items", array.toString(2)).apply()
}
