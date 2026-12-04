package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ClockSyncStatus
import com.example.data.model.WorldCity
import com.example.data.model.WorldCityCatalog
import com.example.data.model.WorldCityClock
import com.example.domain.engine.HijriCalendarEngine
import com.example.domain.engine.SolarTimeEngine
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.WorldTimeViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WorldTimeScreen(
  worldTimeVm: WorldTimeViewModel,
  sessionVm: SessionViewModel,
  onOpenWorldMap: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val syncedUtcMs by worldTimeVm.syncedUtcMs.collectAsStateWithLifecycle()
  val syncStatus by worldTimeVm.syncStatus.collectAsStateWithLifecycle()
  val searchQuery by worldTimeVm.searchQuery.collectAsStateWithLifecycle()
  val favoriteDocs by sessionVm.favoriteCitiesState.collectAsStateWithLifecycle()

  val favoriteIds = remember(favoriteDocs) { favoriteDocs.map { it.cityId }.toSet() }
  val cityClocks =
    remember(syncedUtcMs, favoriteIds, searchQuery, isArabic) {
      worldTimeVm.buildCityClocks(syncedUtcMs, favoriteIds, searchQuery, isArabic)
    }

  var sourceCity by remember { mutableStateOf(WorldCityCatalog.findById("makkah")) }
  var targetCity by remember { mutableStateOf(WorldCityCatalog.findById("london")) }
  var convertHour by remember { mutableIntStateOf(12) }
  var convertMinute by remember { mutableIntStateOf(0) }
  var showConverter by remember { mutableStateOf(false) }

  val utcFormatted =
    SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(syncedUtcMs))
  val syncLabel =
    when (syncStatus) {
      ClockSyncStatus.SYNCED -> strings.syncedStatus
      ClockSyncStatus.SYNCING -> strings.syncingStatus
      ClockSyncStatus.OFFLINE_CACHED -> strings.offlineCachedStatus
    }
  val syncIcon =
    when (syncStatus) {
      ClockSyncStatus.SYNCED -> Icons.Default.CloudDone
      ClockSyncStatus.SYNCING -> Icons.Default.Refresh
      ClockSyncStatus.OFFLINE_CACHED -> Icons.Default.CloudOff
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = strings.globalTimeTitle,
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        OutlinedButton(onClick = onOpenWorldMap, modifier = Modifier.testTag("world_time_open_map_btn")) {
          Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isArabic) "الخريطة" else "Map")
        }
      }
    }

    // UTC Master Synced Clock Card
    item {
      NurGlassCard(highlighted = true) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          NurBadgePill(text = syncLabel, icon = syncIcon)
          OutlinedButton(onClick = { worldTimeVm.syncClockNow() }, modifier = Modifier.testTag("world_time_sync_btn")) {
            Icon(Icons.Default.Refresh, contentDescription = strings.syncNow, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.syncNow)
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Bottom,
        ) {
          Column {
            Text("UTC • IANA TZDB", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(
              text = utcFormatted,
              style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily),
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = HijriCalendarEngine.formatHijriDate(syncedUtcMs, isArabic),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showConverter = !showConverter },
          modifier = Modifier.fillMaxWidth().testTag("world_time_converter_toggle"),
        ) {
          Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings.timeConverter)
        }
      }
    }

    // Interactive City Time Converter
    if (showConverter) {
      item {
        val convertedText =
          worldTimeVm.convertTime(sourceCity, targetCity, convertHour, convertMinute, syncedUtcMs, isArabic)
        NurGlassCard(highlighted = true) {
          Text(strings.timeConverter, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(8.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(WorldCityCatalog.majorCities.take(15), key = { "src_${it.id}" }) { city ->
              FilterChip(
                selected = sourceCity.id == city.id,
                onClick = { sourceCity = city },
                label = { Text(if (isArabic) city.nameAr else city.nameEn) },
              )
            }
          }
          Spacer(Modifier.height(4.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(WorldCityCatalog.majorCities.take(15), key = { "dst_${it.id}" }) { city ->
              FilterChip(
                selected = targetCity.id == city.id,
                onClick = { targetCity = city },
                label = { Text(if (isArabic) city.nameAr else city.nameEn) },
              )
            }
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text =
              String.format(
                Locale.US,
                "%02d:%02d  ->  %s",
                convertHour,
                convertMinute,
                convertedText,
              ),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
          )
          Slider(
            value = (convertHour * 60 + convertMinute).toFloat(),
            onValueChange = { total ->
              val t = total.toInt().coerceIn(0, 1439)
              convertHour = t / 60
              convertMinute = (t % 60) / 15 * 15
            },
            valueRange = 0f..1425f,
            modifier = Modifier.testTag("converter_time_slider"),
          )
        }
      }
    }

    // Search IANA & Global Cities
    item {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { worldTimeVm.updateSearchQuery(it) },
        placeholder = { Text(strings.searchCityHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().testTag("world_time_search_input"),
      )
    }

    items(cityClocks, key = { it.city.id }) { clock ->
      CityClockCard(
        clock = clock,
        isArabic = isArabic,
        strings = strings,
        onToggleFavorite = { sessionVm.toggleFavoriteCity(clock.city) },
      )
    }
  }
}

@Composable
private fun CityClockCard(
  clock: WorldCityClock,
  isArabic: Boolean,
  strings: com.example.ui.theme.NurStrings,
  onToggleFavorite: () -> Unit,
) {
  NurGlassCard(highlighted = clock.isFavorite, modifier = Modifier.testTag("city_clock_card_${clock.city.id}")) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.Top,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(
            imageVector = if (clock.isDaylight) Icons.Default.WbSunny else Icons.Default.NightsStay,
            contentDescription = null,
            tint = if (clock.isDaylight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = if (isArabic) clock.city.nameAr else clock.city.nameEn,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text =
            "${if (isArabic) clock.city.countryAr else clock.city.countryEn} • ${clock.city.zoneId}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${clock.localDateText} • ${clock.hijriDateText}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Column(horizontalAlignment = Alignment.End) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = clock.formattedTime,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.width(2.dp))
          Text(
            text = ":${clock.formattedSeconds}",
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.secondary,
          )
          IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp).testTag("fav_city_btn_${clock.city.id}")) {
            Icon(
              imageVector = if (clock.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
              contentDescription = "Favorite",
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    Spacer(Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      NurBadgePill(text = clock.utcOffsetLabel)
      NurBadgePill(text = clock.diffFromLocalHours)
      if (clock.dstActive) {
        NurBadgePill(
          text = strings.dstActive,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      }
    }
    Spacer(Modifier.height(6.dp))
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(
        text = "${strings.sunrise}: ${clock.sunriseText}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "${strings.sunset}: ${clock.sunsetText}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun WorldMapScreen(
  worldTimeVm: WorldTimeViewModel,
  sessionVm: SessionViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val liveUtcMs by worldTimeVm.syncedUtcMs.collectAsStateWithLifecycle()
  val favoriteDocs by sessionVm.favoriteCitiesState.collectAsStateWithLifecycle()

  var scrubOffsetHours by remember { mutableFloatStateOf(0f) }
  var selectedCityId by remember { mutableStateOf("makkah") }
  val previewUtcMs = liveUtcMs + (scrubOffsetHours * 3_600_000L).toLong()

  val terminator = remember(previewUtcMs / 60_000L) { SolarTimeEngine.computeTerminatorCurve(previewUtcMs) }
  val subsolar = remember(previewUtcMs / 60_000L) { SolarTimeEngine.computeSubsolarPoint(previewUtcMs) }
  val favIds = remember(favoriteDocs) { favoriteDocs.map { it.cityId }.toSet() }
  val mapCities =
    remember(favIds) {
      (WorldCityCatalog.majorCities.filter { it.id in favIds } + WorldCityCatalog.majorCities.take(10))
        .distinctBy { it.id }
    }

  val previewUtcStr =
    SimpleDateFormat("HH:mm 'UTC'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(previewUtcMs))

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.dayNightMapTitle, onBack = onBack)

    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        NurGlassCard(highlighted = true) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(previewUtcStr, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
              Text(
                text =
                  if (isArabic) "نقطة تعامد الشمس: ${"%.1f".format(subsolar.first)}° , ${"%.1f".format(subsolar.second)}°"
                  else "Subsolar: ${"%.1f".format(subsolar.first)}°, ${"%.1f".format(subsolar.second)}°",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (scrubOffsetHours != 0f) {
              OutlinedButton(onClick = { scrubOffsetHours = 0f }) {
                Text(if (isArabic) "الآن" else "Live")
              }
            }
          }

          Spacer(Modifier.height(12.dp))

          // Interactive Solar Terminator Day/Night Canvas
          DayNightTerminatorCanvas(
            terminatorCurve = terminator,
            subsolarLat = subsolar.first,
            subsolarLon = subsolar.second,
            cities = mapCities,
            selectedCityId = selectedCityId,
            utcMs = previewUtcMs,
            modifier = Modifier.fillMaxWidth().aspectRatio(2f).testTag("world_map_canvas"),
          )

          Spacer(Modifier.height(12.dp))
          Text(
            text =
              if (isArabic) "اسحب شريط الوقت لمعاينة حركة الليل والنهار (±١٢ ساعة): ${"%.1f".format(scrubOffsetHours)}h"
              else "Time Scrub (±12h Day/Night Simulation): ${"%.1f".format(scrubOffsetHours)}h",
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = scrubOffsetHours,
            onValueChange = { scrubOffsetHours = it },
            valueRange = -12f..12f,
            modifier = Modifier.testTag("world_map_scrub_slider"),
          )
        }
      }

      item {
        NurSectionHeader(title = if (isArabic) "حالة المدن على الخريطة" else "Cities Daylight Status")
      }

      items(mapCities, key = { it.id }) { city ->
        val isDay = SolarTimeEngine.isDaylightAt(previewUtcMs, city.latitude, city.longitude)
        val isSelected = city.id == selectedCityId
        val cityTime =
          SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone(city.zoneId) }.format(Date(previewUtcMs))
        NurGlassCard(
          highlighted = isSelected,
          onClick = { selectedCityId = city.id },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                imageVector = if (isDay) Icons.Default.WbSunny else Icons.Default.NightsStay,
                contentDescription = null,
                tint = if (isDay) Color(0xFFF3D574) else Color(0xFF9EB4AA),
              )
              Column {
                Text(if (isArabic) city.nameAr else city.nameEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (isSelected) {
                  Text(
                    text = "${"%.2f".format(city.latitude)}°, ${"%.2f".format(city.longitude)}° • ${if (isDay) (if (isArabic) "نهار" else "Daylight") else (if (isArabic) "ليل" else "Night")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
            Text(cityTime, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }
  }
}

@Composable
private fun DayNightTerminatorCanvas(
  terminatorCurve: List<Pair<Double, Double>>,
  subsolarLat: Double,
  subsolarLon: Double,
  cities: List<WorldCity>,
  selectedCityId: String,
  utcMs: Long,
  modifier: Modifier = Modifier,
) {
  // Stylized world continent outlines (lon, lat)
  val continents = remember {
    listOf(
      // North America
      listOf(-168.0 to 65.0, -135.0 to 58.0, -124.0 to 40.0, -110.0 to 24.0, -82.0 to 25.0, -70.0 to 42.0, -55.0 to 52.0, -90.0 to 68.0),
      // South America
      listOf(-80.0 to 10.0, -60.0 to 6.0, -35.0 to -6.0, -40.0 to -22.0, -68.0 to -54.0, -76.0 to -45.0, -81.0 to -4.0),
      // Europe + Asia
      listOf(-10.0 to 36.0, -8.0 to 44.0, 2.0 to 51.0, 12.0 to 58.0, 28.0 to 70.0, 80.0 to 72.0, 140.0 to 68.0, 170.0 to 64.0, 142.0 to 44.0, 122.0 to 30.0, 108.0 to 12.0, 96.0 to 16.0, 78.0 to 8.0, 62.0 to 24.0, 44.0 to 13.0, 34.0 to 31.0, 28.0 to 41.0, 14.0 to 38.0),
      // Africa
      listOf(-17.0 to 15.0, -6.0 to 35.0, 10.0 to 37.0, 32.0 to 31.0, 42.0 to 12.0, 51.0 to 11.0, 40.0 to -10.0, 28.0 to -33.0, 18.0 to -34.0, 12.0 to -16.0, 8.0 to 4.0, -15.0 to 11.0),
      // Australia
      listOf(114.0 to -22.0, 130.0 to -12.0, 142.0 to -11.0, 153.0 to -28.0, 147.0 to -39.0, 130.0 to -32.0, 115.0 to -34.0),
    )
  }

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    fun toX(lon: Double): Float = ((lon + 180.0) / 360.0 * w).toFloat()
    fun toY(lat: Double): Float = ((90.0 - lat) / 180.0 * h).toFloat()

    // Ocean sunlit background
    drawRect(
      brush = Brush.verticalGradient(listOf(Color(0xFF0A2E25), Color(0xFF0F4033), Color(0xFF0A2E25))),
    )

    // Latitude & Longitude grid lines
    for (lon in -120..120 step 60) {
      val gx = toX(lon.toDouble())
      drawLine(Color(0x22D4AF37), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
    }
    for (lat in -60..60 step 30) {
      val gy = toY(lat.toDouble())
      drawLine(Color(0x22D4AF37), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
    }

    // Landmass polygons
    continents.forEach { poly ->
      val path = Path()
      poly.forEachIndexed { idx, (lon, lat) ->
        val x = toX(lon)
        val y = toY(lat)
        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
      }
      path.close()
      drawPath(path, color = Color(0xFF1D5C46), style = Fill)
      drawPath(path, color = Color(0x55D4AF37), style = Stroke(width = 1.5f))
    }

    // Night shadow mask bounded by solar terminator
    if (terminatorCurve.size > 1) {
      val nightPath = Path()
      val nightPoleY = if (subsolarLat >= 0) h else 0f
      nightPath.moveTo(0f, nightPoleY)
      terminatorCurve.forEach { (lon, lat) ->
        nightPath.lineTo(toX(lon), toY(lat))
      }
      nightPath.lineTo(w, nightPoleY)
      nightPath.close()
      drawPath(nightPath, color = Color(0x99040908), style = Fill)

      // Golden twilight terminator line
      val linePath = Path()
      terminatorCurve.forEachIndexed { idx, (lon, lat) ->
        val x = toX(lon)
        val y = toY(lat)
        if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
      }
      drawPath(linePath, color = Color(0xFFD4AF37), style = Stroke(width = 3f))
    }

    // Subsolar sun glow
    val sunCenter = Offset(toX(subsolarLon), toY(subsolarLat))
    drawCircle(Color(0x44F3D574), radius = 22f, center = sunCenter)
    drawCircle(Color(0xFFF3D574), radius = 7f, center = sunCenter)

    // Cities dots
    cities.forEach { city ->
      val pt = Offset(toX(city.longitude), toY(city.latitude))
      val isDay = SolarTimeEngine.isDaylightAt(utcMs, city.latitude, city.longitude)
      val isSel = city.id == selectedCityId
      val color = if (isSel || city.id == "makkah") Color(0xFFD4AF37) else if (isDay) Color(0xFFA7F3D0) else Color(0xFF6FA391)
      if (isSel) {
        drawCircle(color = Color(0x55D4AF37), radius = 14f, center = pt)
      }
      drawCircle(color = color, radius = if (isSel || city.id == "makkah") 7.5f else 4.5f, center = pt)
    }
  }
}
