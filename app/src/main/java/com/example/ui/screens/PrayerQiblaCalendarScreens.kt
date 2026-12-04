package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.AsrMethod
import com.example.data.model.HijriDayCell
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.WorldCityCatalog
import com.example.domain.engine.HijriCalendarEngine
import androidx.compose.foundation.text.KeyboardOptions
import com.example.ui.components.NurBadgePill
import com.example.ui.components.NurGlassCard
import com.example.ui.components.NurLoadingView
import com.example.ui.components.NurSectionHeader
import com.example.ui.components.NurSubTopBar
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.nurStrings
import com.example.ui.viewmodel.PrayerQiblaViewModel
import com.example.ui.viewmodel.SessionViewModel
import java.util.Locale
import kotlin.math.abs

@Composable
fun PrayerTimesScreen(
  prayerVm: PrayerQiblaViewModel,
  sessionVm: SessionViewModel,
  onOpenQibla: () -> Unit,
  onOpenCalendar: () -> Unit,
) {
  val context = LocalContext.current
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val prayerTimes by prayerVm.livePrayerTimes.collectAsStateWithLifecycle()
  val prefs by sessionVm.localPrefs.collectAsStateWithLifecycle()
  val selectedCity by prayerVm.selectedCity.collectAsStateWithLifecycle()

  var showCityPicker by remember { mutableStateOf(false) }
  var cityFilter by remember { mutableStateOf("") }

  val locationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        prayerVm.refreshWithGpsLocation { ok ->
          if (!ok) {
            sessionVm.showBanner(
              if (isArabic) "تعذر تحديد موقع GPS، يرجى اختيار المدينة يدوياً أو تفعيل الموقع"
              else "Unable to get GPS location; please enable location or choose a city"
            )
          }
        }
      } else {
        sessionVm.showBanner(
          if (isArabic) "تم رفض إذن الموقع؛ يتم عرض المواقيت للمدينة المختارة"
          else "Location permission denied; using selected city"
        )
      }
    }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      sessionVm.setAdhanEnabled(granted)
      prayerVm.refreshPrayerTimes()
    }

  if (showCityPicker) {
    AlertDialog(
      onDismissRequest = { showCityPicker = false },
      title = { Text(if (isArabic) "اختر المدينة" else "Select City") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = cityFilter,
            onValueChange = { cityFilter = it },
            placeholder = { Text(strings.searchCityHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("prayer_city_search"),
          )
          val filteredCities =
            remember(cityFilter) {
              val q = cityFilter.trim().lowercase()
              if (q.isBlank()) WorldCityCatalog.majorCities.take(25)
              else WorldCityCatalog.allSearchableCities.filter {
                it.nameAr.lowercase().contains(q) ||
                  it.nameEn.lowercase().contains(q) ||
                  it.countryEn.lowercase().contains(q)
              }.take(25)
            }
          LazyColumn(modifier = Modifier.height(260.dp)) {
            items(filteredCities, key = { it.id }) { city ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clickable {
                      prayerVm.selectCity(city)
                      showCityPicker = false
                    }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(if (isArabic) city.nameAr else city.nameEn, fontWeight = FontWeight.Medium)
                Text(if (isArabic) city.countryAr else city.countryEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showCityPicker = false }) { Text(strings.close) }
      },
    )
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(strings.navPrayer, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onOpenQibla, modifier = Modifier.testTag("prayer_open_qibla_btn")) {
            Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.qibla)
          }
          OutlinedButton(onClick = onOpenCalendar, modifier = Modifier.testTag("prayer_open_calendar_btn")) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    // Location & GPS Controls
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { showCityPicker = true },
          modifier = Modifier.weight(1f).testTag("prayer_pick_city_btn"),
        ) {
          Icon(Icons.Default.LocationCity, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isArabic) selectedCity.nameAr else selectedCity.nameEn, maxLines = 1)
        }
        Button(
          onClick = {
            val granted =
              ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) {
              prayerVm.refreshWithGpsLocation { ok ->
                if (!ok) {
                  sessionVm.showBanner(
                    if (isArabic) "تعذر تحديد موقع GPS، يرجى تفعيل الموقع أو اختيار المدينة"
                    else "Unable to obtain GPS fix; please enable location or pick a city"
                  )
                }
              }
            } else {
              locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
          },
          modifier = Modifier.testTag("prayer_gps_btn"),
        ) {
          Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("GPS")
        }
      }
    }

    val pt = prayerTimes
    if (pt == null) {
      item { NurLoadingView() }
    } else {
      // Hero Countdown Card + Ramadan Imsak/Iftar
      item {
        NurGlassCard(highlighted = true) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(modifier = Modifier.weight(1f)) {
              NurBadgePill(text = pt.hijriLabel)
            }
            NurBadgePill(text = pt.sourceLabel)
          }
          Spacer(Modifier.height(10.dp))
          Text(pt.dateLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Spacer(Modifier.height(6.dp))
          Text(
            text = "${strings.nextPrayer}: ${if (isArabic) pt.nextPrayerNameAr else pt.nextPrayerNameEn} • ${pt.nextPrayerTime}",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "${strings.remaining}: ${pt.countdownText}",
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.secondary,
          )
          Spacer(Modifier.height(12.dp))
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.WbTwilight, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
              Text("${strings.imsak}: ${pt.imsak}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily))
            }
            Text("${strings.iftar}: ${pt.maghrib}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
          }
        }
      }

      // 6 Daily Prayer Cards
      val rows =
        listOf(
          Triple(strings.fajr, pt.fajr, "Fajr" to pt.nextPrayerNameEn),
          Triple(strings.sunrise, pt.sunrise, "Sunrise" to pt.nextPrayerNameEn),
          Triple(strings.dhuhr, pt.dhuhr, "Dhuhr" to pt.nextPrayerNameEn),
          Triple(strings.asr, pt.asr, "Asr" to pt.nextPrayerNameEn),
          Triple(strings.maghrib, pt.maghrib, "Maghrib" to pt.nextPrayerNameEn),
          Triple(strings.isha, pt.isha, "Isha" to pt.nextPrayerNameEn),
        )
      items(rows, key = { it.first }) { (label, timeStr, pair) ->
        val isNext = pair.first.equals(pair.second, ignoreCase = true)
        NurGlassCard(highlighted = isNext, modifier = Modifier.testTag("prayer_card_${pair.first.lowercase()}")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium)
              if (isNext) NurBadgePill(text = strings.nextPrayer)
            }
            Text(
              text = timeStr,
              style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
              color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }

    // Calculation Method, Asr Method & Adhan Alerts
    item {
      NurGlassCard {
        Text(strings.calcMethodLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(PrayerCalcMethod.entries) { method ->
            FilterChip(
              selected = prefs.calculationMethodId == method.id,
              onClick = {
                sessionVm.setCalculationMethod(method.id)
                prayerVm.refreshPrayerTimes()
              },
              label = { Text(if (isArabic) method.nameAr else method.nameEn) },
              modifier = Modifier.testTag("calc_method_${method.id}"),
            )
          }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AsrMethod.entries.forEach { asr ->
            FilterChip(
              selected = prefs.asrMethodId == asr.id,
              onClick = {
                sessionVm.setAsrMethod(asr.id)
                prayerVm.refreshPrayerTimes()
              },
              label = { Text(if (isArabic) asr.nameAr else asr.nameEn) },
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(strings.adhanAlertsLabel, style = MaterialTheme.typography.titleMedium)
          }
          Switch(
            checked = prefs.adhanNotificationsEnabled,
            onCheckedChange = { checked ->
              if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) {
                  sessionVm.setAdhanEnabled(true)
                  prayerVm.refreshPrayerTimes()
                } else {
                  notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
              } else {
                sessionVm.setAdhanEnabled(checked)
                prayerVm.refreshPrayerTimes()
              }
            },
            modifier = Modifier.testTag("adhan_alerts_switch"),
          )
        }
      }
    }
  }
}

@Composable
fun QiblaScreen(
  prayerVm: PrayerQiblaViewModel,
  onBack: () -> Unit,
) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val compass by prayerVm.compassReading.collectAsStateWithLifecycle()
  val selectedCity by prayerVm.selectedCity.collectAsStateWithLifecycle()
  val gpsCoords by prayerVm.deviceGpsCoords.collectAsStateWithLifecycle()
  val isUsingGps by prayerVm.isUsingGps.collectAsStateWithLifecycle()

  val (qiblaBearing, distanceKm) = remember(selectedCity, gpsCoords, isUsingGps) { prayerVm.qiblaBearingAndDistance() }
  val rawDiff = ((qiblaBearing.toFloat() - compass.azimuthDegrees + 540f) % 360f) - 180f
  val isAligned = abs(rawDiff) <= 5f

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.qibla, onBack = onBack)

    Column(
      modifier = Modifier.fillMaxSize().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      NurGlassCard(highlighted = isAligned) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (isUsingGps && gpsCoords != null) (if (isArabic) "موقعي الحالي (GPS)" else "Current GPS Location")
                else (if (isArabic) selectedCity.nameAr else selectedCity.nameEn),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                if (isArabic) "زاوية القبلة: ${qiblaBearing.toInt()}° • المسافة: ${distanceKm.toInt()} كم"
                else "Qibla Bearing: ${qiblaBearing.toInt()}° • Distance: ${distanceKm.toInt()} km",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          NurBadgePill(
            text =
              if (isAligned) (if (isArabic) "متجه للقبلة" else "Aligned")
              else "${compass.azimuthDegrees.toInt()}°",
          )
        }
      }

      // Luxury Astrolabe Qibla Compass Canvas
      val primaryColor = MaterialTheme.colorScheme.primary
      val secondaryColor = MaterialTheme.colorScheme.secondary
      val surfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh

      Box(
        modifier = Modifier.size(290.dp).testTag("qibla_compass_dial"),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension / 2f
          val center = Offset(size.width / 2f, size.height / 2f)

          drawCircle(
            color = if (isAligned) secondaryColor.copy(alpha = 0.2f) else surfaceColor,
            radius = radius,
            center = center,
          )
          drawCircle(
            color = if (isAligned) secondaryColor else primaryColor,
            radius = radius - 6f,
            center = center,
            style = Stroke(width = if (isAligned) 8f else 4f),
          )

          // Rotate dial smoothly opposite device azimuth
          rotate(degrees = -compass.azimuthDegrees, pivot = center) {
            for (deg in 0 until 360 step 15) {
              val isMajor = deg % 90 == 0
              rotate(degrees = deg.toFloat(), pivot = center) {
                drawLine(
                  color = if (isMajor) primaryColor else primaryColor.copy(alpha = 0.35f),
                  start = Offset(center.x, center.y - radius + 14f),
                  end = Offset(center.x, center.y - radius + (if (isMajor) 34f else 22f)),
                  strokeWidth = if (isMajor) 4f else 2f,
                )
              }
            }

            // Qibla Kaaba Pointer Arrow at qiblaBearing
            rotate(degrees = qiblaBearing.toFloat(), pivot = center) {
              val arrowPath =
                Path().apply {
                  moveTo(center.x, center.y - radius + 36f)
                  lineTo(center.x - 16f, center.y - radius + 76f)
                  lineTo(center.x + 16f, center.y - radius + 76f)
                  close()
                }
              drawPath(arrowPath, color = if (isAligned) secondaryColor else primaryColor)
              drawLine(
                color = if (isAligned) secondaryColor else primaryColor,
                start = center,
                end = Offset(center.x, center.y - radius + 72f),
                strokeWidth = 6f,
              )
            }
          }

          // Center Kaaba gold/black emblem
          drawCircle(color = Color(0xFF0A0F0D), radius = 26f, center = center)
          drawCircle(color = Color(0xFFD4AF37), radius = 26f, center = center, style = Stroke(width = 3f))
        }
      }

      NurGlassCard {
        Text(
          text =
            if (compass.hasHardwareSensor) {
              if (isArabic) "حرّك الهاتف بشكل رقم 8 لمعايرة البوصلة بدقة. الدرجة الذهبية تشير نحو الكعبة المشرفة."
              else "Move your device in a figure-8 to calibrate. Align the gold Kaaba pointer straight up."
            } else {
              if (isArabic) "مستشعر المغناطيسية غير متاح على هذا الجهاز؛ زاوية القبلة المحسوبة فلكياً هي ${qiblaBearing.toInt()}° من الشمال الحقيقي."
              else "Magnetometer sensor unavailable on this device; calculated true-north Qibla bearing is ${qiblaBearing.toInt()}°."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
fun CalendarScreen(onBack: () -> Unit) {
  val strings = nurStrings()
  val isArabic = LocalAppLanguage.current == "ar"
  val todayMs = remember { System.currentTimeMillis() }
  val (todayYear, todayMonth, _) = remember { HijriCalendarEngine.currentHijriTriple(todayMs) }

  var viewYear by remember { mutableIntStateOf(todayYear) }
  var viewMonth by remember { mutableIntStateOf(todayMonth) }
  var selectedCell by remember { mutableStateOf<HijriDayCell?>(null) }

  // Bidirectional converter draft text states (avoids mid-keystroke clamping)
  var isGregorianToHijri by remember { mutableStateOf(true) }
  var yearText by remember { mutableStateOf("2026") }
  var monthText by remember { mutableStateOf("3") }
  var dayText by remember { mutableStateOf("15") }

  val cells = remember(viewYear, viewMonth) { HijriCalendarEngine.buildHijriMonthGrid(viewYear, viewMonth, todayMs) }
  val monthTitle = "${HijriCalendarEngine.getMonthName(viewMonth, isArabic)} $viewYear"

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    NurSubTopBar(title = strings.calendar, onBack = onBack)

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
            IconButton(
              onClick = {
                if (viewMonth == 1) {
                  viewMonth = 12
                  viewYear -= 1
                } else viewMonth -= 1
              },
              modifier = Modifier.testTag("calendar_prev_month_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(monthTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
              Text(HijriCalendarEngine.formatHijriDate(todayMs, isArabic), style = MaterialTheme.typography.bodySmall)
            }
            IconButton(
              onClick = {
                if (viewMonth == 12) {
                  viewMonth = 1
                  viewYear += 1
                } else viewMonth += 1
              },
              modifier = Modifier.testTag("calendar_next_month_btn"),
            ) {
              Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
            }
          }

          Spacer(Modifier.height(10.dp))

          // 7-day header
          val dayNames =
            if (isArabic) listOf("ح", "ن", "ث", "ر", "خ", "ج", "س")
            else listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            dayNames.forEach { d ->
              Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
          Spacer(Modifier.height(6.dp))

          cells.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              week.forEach { cell ->
                val isSelected =
                  selectedCell?.let {
                    it.hijriYear == cell.hijriYear && it.hijriMonth == cell.hijriMonth && it.hijriDay == cell.hijriDay
                  } == true
                Surface(
                  modifier =
                    Modifier.weight(1f)
                      .aspectRatio(0.95f)
                      .padding(vertical = 2.dp)
                      .clickable { selectedCell = cell },
                  shape = RoundedCornerShape(10.dp),
                  color =
                    when {
                      cell.isToday -> MaterialTheme.colorScheme.primary
                      isSelected -> MaterialTheme.colorScheme.primaryContainer
                      cell.occasionAr != null && cell.isCurrentMonth -> MaterialTheme.colorScheme.secondaryContainer
                      cell.isCurrentMonth -> MaterialTheme.colorScheme.surface
                      else -> Color.Transparent
                    },
                  border =
                    when {
                      isSelected -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                      cell.isCurrentMonth -> BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                      else -> null
                    },
                ) {
                  Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Text(
                      text = "${cell.hijriDay}",
                      style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                      color =
                        when {
                          cell.isToday -> MaterialTheme.colorScheme.onPrimary
                          cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurface
                          else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        },
                      fontWeight = if (cell.isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                    Text(
                      text = "${cell.gregorianDay}/${cell.gregorianMonth}",
                      style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                      color =
                        if (cell.isToday) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    )
                  }
                }
              }
            }
          }

          selectedCell?.let { cell ->
            Spacer(Modifier.height(10.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "${cell.hijriDay} ${HijriCalendarEngine.getMonthName(cell.hijriMonth, isArabic)} ${cell.hijriYear} • ${cell.gregorianYear}-${cell.gregorianMonth.toString().padStart(2, '0')}-${cell.gregorianDay.toString().padStart(2, '0')}",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.primary,
                )
                val occasionTitle = if (isArabic) cell.occasionAr else cell.occasionEn
                if (!occasionTitle.isNullOrBlank()) {
                  Text(occasionTitle, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }
      }

      // Hijri <-> Gregorian Date Converter
      item {
        NurGlassCard {
          Text(
            text = if (isArabic) "تحويل التاريخ (ميلادي ↔ هجري)" else "Date Converter (Gregorian <-> Hijri)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = isGregorianToHijri,
              onClick = {
                if (!isGregorianToHijri) {
                  isGregorianToHijri = true
                  yearText = "2026"
                  monthText = "3"
                  dayText = "15"
                }
              },
              label = { Text(if (isArabic) "ميلادي ← هجري" else "Gregorian → Hijri") },
            )
            FilterChip(
              selected = !isGregorianToHijri,
              onClick = {
                if (isGregorianToHijri) {
                  isGregorianToHijri = false
                  yearText = todayYear.toString()
                  monthText = todayMonth.toString()
                  dayText = "1"
                }
              },
              label = { Text(if (isArabic) "هجري ← ميلادي" else "Hijri → Gregorian") },
            )
          }
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = yearText,
              onValueChange = { if (it.length <= 4) yearText = it.filter(Char::isDigit) },
              label = { Text(if (isArabic) "السنة" else "Year") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = monthText,
              onValueChange = { if (it.length <= 2) monthText = it.filter(Char::isDigit) },
              label = { Text(if (isArabic) "الشهر" else "Month") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = dayText,
              onValueChange = { if (it.length <= 2) dayText = it.filter(Char::isDigit) },
              label = { Text(if (isArabic) "اليوم" else "Day") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          Spacer(Modifier.height(10.dp))
          val y = yearText.toIntOrNull()
          val m = monthText.toIntOrNull()
          val d = dayText.toIntOrNull()
          val convertedText =
            if (isGregorianToHijri) {
              if (y != null && y in 1900..2100 && m != null && m in 1..12 && d != null && d in 1..31) {
                HijriCalendarEngine.gregorianToHijri(y, m, d, isArabic)
              } else {
                if (isArabic) "أدخل تاريخاً صحيحاً (سنة 1900-2100، شهر 1-12، يوم 1-31)"
                else "Enter a valid date (Year 1900-2100, Month 1-12, Day 1-31)"
              }
            } else {
              if (y != null && y in 1300..1550 && m != null && m in 1..12 && d != null && d in 1..30) {
                HijriCalendarEngine.hijriToGregorian(y, m, d)
              } else {
                if (isArabic) "أدخل تاريخاً هجرياً صحيحاً (سنة 1300-1550، شهر 1-12، يوم 1-30)"
                else "Enter a valid Hijri date (Year 1300-1550, Month 1-12, Day 1-30)"
              }
            }
          Text(
            text = convertedText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      item {
        NurSectionHeader(title = if (isArabic) "المناسبات الإسلامية" else "Sacred Islamic Occasions")
      }

      items(AdhkarAndHadithCatalog.islamicOccasions, key = { "${it.hijriMonth}_${it.hijriDay}" }) { occ ->
        NurGlassCard {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
              Text(if (isArabic) occ.titleAr else occ.titleEn, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(if (isArabic) occ.descriptionAr else occ.descriptionEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NurBadgePill(text = "${occ.hijriDay} ${HijriCalendarEngine.getMonthName(occ.hijriMonth, isArabic)}")
          }
        }
      }
    }
  }
}
