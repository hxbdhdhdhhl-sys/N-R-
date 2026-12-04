package com.example.data.model

import java.util.TimeZone

object WorldCityCatalog {
  val majorCities: List<WorldCity> =
    listOf(
      // Middle East & North Africa
      WorldCity("makkah", "مكة المكرمة", "Makkah", "السعودية", "Saudi Arabia", "Asia/Riyadh", 21.4225, 39.8262),
      WorldCity("madinah", "المدينة المنورة", "Madinah", "السعودية", "Saudi Arabia", "Asia/Riyadh", 24.4672, 39.6112),
      WorldCity("riyadh", "الرياض", "Riyadh", "السعودية", "Saudi Arabia", "Asia/Riyadh", 24.7136, 46.6753),
      WorldCity("jeddah", "جدة", "Jeddah", "السعودية", "Saudi Arabia", "Asia/Riyadh", 21.4858, 39.1925),
      WorldCity("cairo", "القاهرة", "Cairo", "مصر", "Egypt", "Africa/Cairo", 30.0444, 31.2357),
      WorldCity("alexandria", "الإسكندرية", "Alexandria", "مصر", "Egypt", "Africa/Cairo", 31.2001, 29.9187),
      WorldCity("dubai", "دبي", "Dubai", "الإمارات", "UAE", "Asia/Dubai", 25.2048, 55.2708),
      WorldCity("abudhabi", "أبوظبي", "Abu Dhabi", "الإمارات", "UAE", "Asia/Dubai", 24.4539, 54.3773),
      WorldCity("doha", "الدوحة", "Doha", "قطر", "Qatar", "Asia/Qatar", 25.2854, 51.5310),
      WorldCity("kuwait", "الكويت", "Kuwait City", "الكويت", "Kuwait", "Asia/Kuwait", 29.3759, 47.9774),
      WorldCity("manama", "المنامة", "Manama", "البحرين", "Bahrain", "Asia/Bahrain", 26.2285, 50.5860),
      WorldCity("muscat", "مسقط", "Muscat", "عُمان", "Oman", "Asia/Muscat", 23.5880, 58.3829),
      WorldCity("amman", "عمّان", "Amman", "الأردن", "Jordan", "Asia/Amman", 31.9454, 35.9284),
      WorldCity("jerusalem", "القدس", "Jerusalem", "فلسطين", "Palestine", "Asia/Jerusalem", 31.7683, 35.2137),
      WorldCity("beirut", "بيروت", "Beirut", "لبنان", "Lebanon", "Asia/Beirut", 33.8938, 35.5018),
      WorldCity("damascus", "دمشق", "Damascus", "سوريا", "Syria", "Asia/Damascus", 33.5138, 36.2765),
      WorldCity("baghdad", "بغداد", "Baghdad", "العراق", "Iraq", "Asia/Baghdad", 33.3152, 44.3661),
      WorldCity("sanaa", "صنعاء", "Sanaa", "اليمن", "Yemen", "Asia/Aden", 15.3694, 44.1910),
      WorldCity("casablanca", "الدار البيضاء", "Casablanca", "المغرب", "Morocco", "Africa/Casablanca", 33.5731, -7.5898),
      WorldCity("rabat", "الرباط", "Rabat", "المغرب", "Morocco", "Africa/Casablanca", 34.0209, -6.8416),
      WorldCity("algiers", "الجزائر", "Algiers", "الجزائر", "Algeria", "Africa/Algiers", 36.7538, 3.0588),
      WorldCity("tunis", "تونس", "Tunis", "تونس", "Tunisia", "Africa/Tunis", 36.8065, 10.1815),
      WorldCity("tripoli", "طرابلس", "Tripoli", "ليبيا", "Libya", "Africa/Tripoli", 32.8872, 13.1913),
      WorldCity("khartoum", "الخرطوم", "Khartoum", "السودان", "Sudan", "Africa/Khartoum", 15.5007, 32.5599),
      WorldCity("istanbul", "إسطنبول", "Istanbul", "تركيا", "Turkey", "Europe/Istanbul", 41.0082, 28.9784),
      WorldCity("ankara", "أنقرة", "Ankara", "تركيا", "Turkey", "Europe/Istanbul", 39.9334, 32.8597),
      WorldCity("tehran", "طهران", "Tehran", "إيران", "Iran", "Asia/Tehran", 35.6892, 51.3890),
      // South, Central & Southeast Asia
      WorldCity("karachi", "كراتشي", "Karachi", "باكستان", "Pakistan", "Asia/Karachi", 24.8607, 67.0011),
      WorldCity("islamabad", "إسلام أباد", "Islamabad", "باكستان", "Pakistan", "Asia/Karachi", 33.6844, 73.0479),
      WorldCity("lahore", "لاهور", "Lahore", "باكستان", "Pakistan", "Asia/Karachi", 31.5204, 74.3587),
      WorldCity("dhaka", "دكا", "Dhaka", "بنغلاديش", "Bangladesh", "Asia/Dhaka", 23.8103, 90.4125),
      WorldCity("delhi", "نيودلهي", "New Delhi", "الهند", "India", "Asia/Kolkata", 28.6139, 77.2090),
      WorldCity("mumbai", "مومباي", "Mumbai", "الهند", "India", "Asia/Kolkata", 19.0760, 72.8777),
      WorldCity("kualalumpur", "كوالالمبور", "Kuala Lumpur", "ماليزيا", "Malaysia", "Asia/Kuala_Lumpur", 3.1390, 101.6869),
      WorldCity("jakarta", "جاكرتا", "Jakarta", "إندونيسيا", "Indonesia", "Asia/Jakarta", -6.2088, 106.8456),
      WorldCity("singapore", "سنغافورة", "Singapore", "سنغافورة", "Singapore", "Asia/Singapore", 1.3521, 103.8198),
      WorldCity("bangkok", "بانكوك", "Bangkok", "تايلاند", "Thailand", "Asia/Bangkok", 13.7563, 100.5018),
      WorldCity("tokyo", "طوكيو", "Tokyo", "اليابان", "Japan", "Asia/Tokyo", 35.6762, 139.6503),
      WorldCity("seoul", "سول", "Seoul", "كوريا الجنوبية", "South Korea", "Asia/Seoul", 37.5665, 126.9780),
      WorldCity("beijing", "بكين", "Beijing", "الصين", "China", "Asia/Shanghai", 39.9042, 116.4074),
      WorldCity("shanghai", "شنغهاي", "Shanghai", "الصين", "China", "Asia/Shanghai", 31.2304, 121.4737),
      WorldCity("hongkong", "هونغ كونغ", "Hong Kong", "الصين", "Hong Kong", "Asia/Hong_Kong", 22.3193, 114.1694),
      WorldCity("tashkent", "طشقند", "Tashkent", "أوزبكستان", "Uzbekistan", "Asia/Tashkent", 41.2995, 69.2401),
      WorldCity("almaty", "ألماتي", "Almaty", "كازاخستان", "Kazakhstan", "Asia/Almaty", 43.2220, 76.8512),
      WorldCity("baku", "باكو", "Baku", "أذربيجان", "Azerbaijan", "Asia/Baku", 40.4093, 49.8671),
      WorldCity("manila", "مانيلا", "Manila", "الفلبين", "Philippines", "Asia/Manila", 14.5995, 120.9842),
      WorldCity("sydney", "سيدني", "Sydney", "أستراليا", "Australia", "Australia/Sydney", -33.8688, 151.2093),
      WorldCity("melbourne", "ملبورن", "Melbourne", "أستراليا", "Australia", "Australia/Melbourne", -37.8136, 144.9631),
      WorldCity("auckland", "أوكلاند", "Auckland", "نيوزيلندا", "New Zealand", "Pacific/Auckland", -36.8485, 174.7633),
      // Europe
      WorldCity("london", "لندن", "London", "المملكة المتحدة", "United Kingdom", "Europe/London", 51.5074, -0.1278),
      WorldCity("paris", "باريس", "Paris", "فرنسا", "France", "Europe/Paris", 48.8566, 2.3522),
      WorldCity("berlin", "برلين", "Berlin", "ألمانيا", "Germany", "Europe/Berlin", 52.5200, 13.4050),
      WorldCity("frankfurt", "فرانكفورت", "Frankfurt", "ألمانيا", "Germany", "Europe/Berlin", 50.1109, 8.6821),
      WorldCity("amsterdam", "أمستردام", "Amsterdam", "هولندا", "Netherlands", "Europe/Amsterdam", 52.3676, 4.9041),
      WorldCity("brussels", "بروكسل", "Brussels", "بلجيكا", "Belgium", "Europe/Brussels", 50.8503, 4.3517),
      WorldCity("madrid", "مدريد", "Madrid", "إسبانيا", "Spain", "Europe/Madrid", 40.4168, -3.7038),
      WorldCity("barcelona", "برشلونة", "Barcelona", "إسبانيا", "Spain", "Europe/Madrid", 41.3874, 2.1686),
      WorldCity("rome", "روما", "Rome", "إيطاليا", "Italy", "Europe/Rome", 41.9028, 12.4964),
      WorldCity("zurich", "زيورخ", "Zurich", "سويسرا", "Switzerland", "Europe/Zurich", 47.3769, 8.5417),
      WorldCity("vienna", "فيينا", "Vienna", "النمسا", "Austria", "Europe/Vienna", 48.2082, 16.3738),
      WorldCity("stockholm", "ستوكهولم", "Stockholm", "السويد", "Sweden", "Europe/Stockholm", 59.3293, 18.0686),
      WorldCity("oslo", "أوسلو", "Oslo", "النرويج", "Norway", "Europe/Oslo", 59.9139, 10.7522),
      WorldCity("sarajevo", "سراييفو", "Sarajevo", "البوسنة والهرسك", "Bosnia & Herzegovina", "Europe/Sarajevo", 43.8563, 18.4131),
      WorldCity("athens", "أثينا", "Athens", "اليونان", "Greece", "Europe/Athens", 37.9838, 23.7275),
      WorldCity("moscow", "موسكو", "Moscow", "روسيا", "Russia", "Europe/Moscow", 55.7558, 37.6173),
      // Americas
      WorldCity("newyork", "نيويورك", "New York", "الولايات المتحدة", "United States", "America/New_York", 40.7128, -74.0060),
      WorldCity("washington", "واشنطن", "Washington D.C.", "الولايات المتحدة", "United States", "America/New_York", 38.9072, -77.0369),
      WorldCity("chicago", "شيكاغو", "Chicago", "الولايات المتحدة", "United States", "America/Chicago", 41.8781, -87.6298),
      WorldCity("houston", "هيوستن", "Houston", "الولايات المتحدة", "United States", "America/Chicago", 29.7604, -95.3698),
      WorldCity("losangeles", "لوس أنجلوس", "Los Angeles", "الولايات المتحدة", "United States", "America/Los_Angeles", 34.0522, -118.2437),
      WorldCity("sanfrancisco", "سان فرانسيسكو", "San Francisco", "الولايات المتحدة", "United States", "America/Los_Angeles", 37.7749, -122.4194),
      WorldCity("toronto", "تورنتو", "Toronto", "كندا", "Canada", "America/Toronto", 43.6532, -79.3832),
      WorldCity("montreal", "مونتريال", "Montreal", "كندا", "Canada", "America/Toronto", 45.5017, -73.5673),
      WorldCity("vancouver", "فانكوفر", "Vancouver", "كندا", "Canada", "America/Vancouver", 49.2827, -123.1207),
      WorldCity("mexicocity", "مكسيكو سيتي", "Mexico City", "المكسيك", "Mexico", "America/Mexico_City", 19.4326, -99.1332),
      WorldCity("saopaulo", "ساو باولو", "São Paulo", "البرازيل", "Brazil", "America/Sao_Paulo", -23.5505, -46.6333),
      WorldCity("buenosaires", "بوينس آيرس", "Buenos Aires", "الأرجنتين", "Argentina", "America/Argentina/Buenos_Aires", -34.6037, -58.3816),
      WorldCity("bogota", "بوغوتا", "Bogotá", "كولومبيا", "Colombia", "America/Bogota", 4.7110, -74.0721),
      // Sub-Saharan Africa
      WorldCity("lagos", "لاغوس", "Lagos", "نيجيريا", "Nigeria", "Africa/Lagos", 6.5244, 3.3792),
      WorldCity("abuja", "أبوجا", "Abuja", "نيجيريا", "Nigeria", "Africa/Lagos", 9.0765, 7.3986),
      WorldCity("dakar", "داكار", "Dakar", "السنغال", "Senegal", "Africa/Dakar", 14.7167, -17.4677),
      WorldCity("nairobi", "نيروبي", "Nairobi", "كينيا", "Kenya", "Africa/Nairobi", -1.2921, 36.8219),
      WorldCity("addisababa", "أديس أبابا", "Addis Ababa", "إثيوبيا", "Ethiopia", "Africa/Addis_Ababa", 9.0320, 38.7469),
      WorldCity("mogadishu", "مقديشو", "Mogadishu", "الصومال", "Somalia", "Africa/Mogadishu", 2.0469, 45.3182),
      WorldCity("johannesburg", "جوهانسبرغ", "Johannesburg", "جنوب أفريقيا", "South Africa", "Africa/Johannesburg", -26.2041, 28.0473),
      WorldCity("capetown", "كيب تاون", "Cape Town", "جنوب أفريقيا", "South Africa", "Africa/Johannesburg", -33.9249, 18.4241),
    )

  /**
   * Builds searchable WorldCity entries for every IANA ZoneId available in the Android ICU/TZDB
   * beyond the curated coordinates list so any country/city timezone in the world can be queried.
   */
  val allSearchableCities: List<WorldCity> by lazy {
    val curatedByZone = majorCities.associateBy { it.zoneId }
    val ianaExtras =
      TimeZone.getAvailableIDs()
        .asSequence()
        .filter { it.contains("/") && !it.startsWith("Etc/") && !it.startsWith("SystemV/") }
        .filterNot { curatedByZone.containsKey(it) }
        .distinct()
        .map { zoneId ->
          val parts = zoneId.split("/")
          val region = parts.firstOrNull().orEmpty().replace("_", " ")
          val city = parts.lastOrNull().orEmpty().replace("_", " ")
          val safeId = "tz_" + zoneId.lowercase().replace(Regex("[^a-z0-9]+"), "_")
          val estLon =
            (TimeZone.getTimeZone(zoneId).rawOffset / 3_600_000.0 * 15.0).coerceIn(-180.0, 180.0)
          val estLat =
            when (parts.firstOrNull()) {
              "Europe" -> 48.5
              "Asia" -> 32.0
              "America" -> 35.0
              "Africa" -> 6.0
              "Australia" -> -26.0
              "Pacific" -> -15.0
              "Atlantic" -> 28.0
              "Indian" -> -10.0
              "Antarctica" -> -75.0
              else -> 25.0
            }
          WorldCity(
            id = safeId,
            nameAr = city,
            nameEn = city,
            countryAr = region,
            countryEn = region,
            zoneId = zoneId,
            latitude = estLat,
            longitude = estLon,
          )
        }
        .toList()
    majorCities + ianaExtras
  }

  fun findById(id: String): WorldCity =
    allSearchableCities.firstOrNull { it.id == id } ?: majorCities.first()
}
