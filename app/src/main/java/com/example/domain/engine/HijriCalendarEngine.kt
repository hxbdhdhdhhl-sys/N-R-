package com.example.domain.engine

import android.icu.util.Calendar as IcuCalendar
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.HijriDayCell
import java.util.Calendar
import java.util.Date

object HijriCalendarEngine {
  private val arabicMonths =
    listOf(
      "محرم",
      "صفر",
      "ربيع الأول",
      "ربيع الآخر",
      "جمادى الأولى",
      "جمادى الآخرة",
      "رجب",
      "شعبان",
      "رمضان",
      "شوال",
      "ذو القعدة",
      "ذو الحجة",
    )

  private val englishMonths =
    listOf(
      "Muharram",
      "Safar",
      "Rabi' al-Awwal",
      "Rabi' al-Thani",
      "Jumada al-Ula",
      "Jumada al-Akhirah",
      "Rajab",
      "Sha'ban",
      "Ramadan",
      "Shawwal",
      "Dhul-Qi'dah",
      "Dhul-Hijjah",
    )

  fun getMonthName(monthOneBased: Int, isArabic: Boolean): String {
    val idx = (monthOneBased - 1).coerceIn(0, 11)
    return if (isArabic) arabicMonths[idx] else englishMonths[idx]
  }

  fun currentHijriTriple(epochMs: Long = System.currentTimeMillis()): Triple<Int, Int, Int> {
    val cal = IslamicCalendar(ULocale.ENGLISH)
    cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    cal.time = Date(epochMs)
    val day = cal.get(IcuCalendar.DAY_OF_MONTH)
    val month = cal.get(IcuCalendar.MONTH) + 1
    val year = cal.get(IcuCalendar.YEAR)
    return Triple(year, month, day)
  }

  fun formatHijriDate(epochMs: Long, isArabic: Boolean): String {
    val (y, m, d) = currentHijriTriple(epochMs)
    val monthName = getMonthName(m, isArabic)
    return if (isArabic) "$d $monthName $y هـ" else "$d $monthName $y AH"
  }

  fun buildHijriMonthGrid(hijriYear: Int, hijriMonthOneBased: Int, todayMs: Long): List<HijriDayCell> {
    val (todayY, todayM, todayD) = currentHijriTriple(todayMs)
    val cal = IslamicCalendar(ULocale.ENGLISH)
    cal.calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    cal.clear()
    cal.set(hijriYear, hijriMonthOneBased - 1, 1)

    val daysInMonth = cal.getActualMaximum(IcuCalendar.DAY_OF_MONTH)
    val firstDayOfWeek = cal.get(IcuCalendar.DAY_OF_WEEK) // Sunday = 1 .. Saturday = 7
    val leadingBlanks = firstDayOfWeek - 1

    val greg = Calendar.getInstance()
    val cells = ArrayList<HijriDayCell>(42)

    // Leading filler days from previous month
    for (i in leadingBlanks downTo 1) {
      val prevCal = IslamicCalendar(ULocale.ENGLISH).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        time = cal.time
        add(IcuCalendar.DAY_OF_MONTH, -i)
      }
      greg.time = prevCal.time
      cells.add(
        HijriDayCell(
          hijriDay = prevCal.get(IcuCalendar.DAY_OF_MONTH),
          hijriMonth = prevCal.get(IcuCalendar.MONTH) + 1,
          hijriYear = prevCal.get(IcuCalendar.YEAR),
          gregorianDay = greg.get(Calendar.DAY_OF_MONTH),
          gregorianMonth = greg.get(Calendar.MONTH) + 1,
          gregorianYear = greg.get(Calendar.YEAR),
          isCurrentMonth = false,
          isToday = false,
        )
      )
    }

    for (day in 1..daysInMonth) {
      cal.set(hijriYear, hijriMonthOneBased - 1, day)
      greg.time = cal.time
      val occasion =
        AdhkarAndHadithCatalog.islamicOccasions.firstOrNull {
          it.hijriMonth == hijriMonthOneBased && it.hijriDay == day
        }
      cells.add(
        HijriDayCell(
          hijriDay = day,
          hijriMonth = hijriMonthOneBased,
          hijriYear = hijriYear,
          gregorianDay = greg.get(Calendar.DAY_OF_MONTH),
          gregorianMonth = greg.get(Calendar.MONTH) + 1,
          gregorianYear = greg.get(Calendar.YEAR),
          isCurrentMonth = true,
          isToday = (hijriYear == todayY && hijriMonthOneBased == todayM && day == todayD),
          occasionAr = occasion?.titleAr,
          occasionEn = occasion?.titleEn,
        )
      )
    }

    while (cells.size % 7 != 0) {
      val extraOffset = cells.size - leadingBlanks - daysInMonth + 1
      val nextCal = IslamicCalendar(ULocale.ENGLISH).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
        clear()
        set(hijriYear, hijriMonthOneBased - 1, daysInMonth)
        add(IcuCalendar.DAY_OF_MONTH, extraOffset)
      }
      greg.time = nextCal.time
      cells.add(
        HijriDayCell(
          hijriDay = nextCal.get(IcuCalendar.DAY_OF_MONTH),
          hijriMonth = nextCal.get(IcuCalendar.MONTH) + 1,
          hijriYear = nextCal.get(IcuCalendar.YEAR),
          gregorianDay = greg.get(Calendar.DAY_OF_MONTH),
          gregorianMonth = greg.get(Calendar.MONTH) + 1,
          gregorianYear = greg.get(Calendar.YEAR),
          isCurrentMonth = false,
          isToday = false,
        )
      )
    }
    return cells
  }

  fun gregorianToHijri(year: Int, monthOneBased: Int, day: Int, isArabic: Boolean): String {
    val gCal = Calendar.getInstance().apply {
      clear()
      set(year, monthOneBased - 1, day, 12, 0, 0)
    }
    return formatHijriDate(gCal.timeInMillis, isArabic)
  }

  fun hijriToGregorian(hijriYear: Int, hijriMonthOneBased: Int, hijriDay: Int): String {
    val cal = IslamicCalendar(ULocale.ENGLISH).apply {
      calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
      clear()
      set(hijriYear, hijriMonthOneBased - 1, hijriDay)
    }
    val g = Calendar.getInstance().apply { time = cal.time }
    return "${g.get(Calendar.YEAR)}-${(g.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}-${g.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')}"
  }
}
