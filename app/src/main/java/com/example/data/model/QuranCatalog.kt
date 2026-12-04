package com.example.data.model

object QuranCatalog {
  private val ARABIC_DIACRITICS_REGEX =
    Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")

  /**
   * Strips Arabic diacritics (tashkeel), Quranic annotation marks, and tatweel,
   * and normalizes Alef, Ya/Alef-Maksura, and Ta-Marbuta forms for resilient search.
   */
  fun normalizeArabic(input: String): String {
    if (input.isBlank()) return ""
    val stripped = input.replace(ARABIC_DIACRITICS_REGEX, "")
    val sb = StringBuilder(stripped.length)
    for (ch in stripped) {
      when (ch) {
        'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
        'ى' -> sb.append('ي')
        'ة' -> sb.append('ه')
        'ؤ' -> sb.append('و')
        'ئ' -> sb.append('ي')
        else -> sb.append(ch)
      }
    }
    return sb.toString().replace(Regex("\\s+"), " ").trim()
  }

  val all114Surahs: List<SurahSummary> = listOf(
    SurahSummary(1, "سُورَةُ ٱلْفَاتِحَةِ", "Al-Faatiha", "The Opening", "Meccan", 7, 1),
    SurahSummary(2, "سُورَةُ البَقَرَةِ", "Al-Baqara", "The Cow", "Medinan", 286, 2),
    SurahSummary(3, "سُورَةُ آلِ عِمۡرَانَ", "Aal-i-Imraan", "The Family of Imraan", "Medinan", 200, 50),
    SurahSummary(4, "سُورَةُ النِّسَاءِ", "An-Nisaa", "The Women", "Medinan", 176, 77),
    SurahSummary(5, "سُورَةُ المَائـِدَةِ", "Al-Maaida", "The Table", "Medinan", 120, 106),
    SurahSummary(6, "سُورَةُ الأَنۡعَامِ", "Al-An'aam", "The Cattle", "Meccan", 165, 128),
    SurahSummary(7, "سُورَةُ الأَعۡرَافِ", "Al-A'raaf", "The Heights", "Meccan", 206, 151),
    SurahSummary(8, "سُورَةُ الأَنفَالِ", "Al-Anfaal", "The Spoils of War", "Medinan", 75, 177),
    SurahSummary(9, "سُورَةُ التَّوۡبَةِ", "At-Tawba", "The Repentance", "Medinan", 129, 187),
    SurahSummary(10, "سُورَةُ يُونُسَ", "Yunus", "Jonas", "Meccan", 109, 208),
    SurahSummary(11, "سُورَةُ هُودٍ", "Hud", "Hud", "Meccan", 123, 221),
    SurahSummary(12, "سُورَةُ يُوسُفَ", "Yusuf", "Joseph", "Meccan", 111, 235),
    SurahSummary(13, "سُورَةُ الرَّعۡدِ", "Ar-Ra'd", "The Thunder", "Medinan", 43, 249),
    SurahSummary(14, "سُورَةُ إِبۡرَاهِيمَ", "Ibrahim", "Abraham", "Meccan", 52, 255),
    SurahSummary(15, "سُورَةُ الحِجۡرِ", "Al-Hijr", "The Rock", "Meccan", 99, 262),
    SurahSummary(16, "سُورَةُ النَّحۡلِ", "An-Nahl", "The Bee", "Meccan", 128, 267),
    SurahSummary(17, "سُورَةُ الإِسۡرَاءِ", "Al-Israa", "The Night Journey", "Meccan", 111, 282),
    SurahSummary(18, "سُورَةُ الكَهۡفِ", "Al-Kahf", "The Cave", "Meccan", 110, 293),
    SurahSummary(19, "سُورَةُ مَرۡيَمَ", "Maryam", "Mary", "Meccan", 98, 305),
    SurahSummary(20, "سُورَةُ طه", "Taa-Haa", "Taa-Haa", "Meccan", 135, 312),
    SurahSummary(21, "سُورَةُ الأَنبِيَاءِ", "Al-Anbiyaa", "The Prophets", "Meccan", 112, 322),
    SurahSummary(22, "سُورَةُ الحَجِّ", "Al-Hajj", "The Pilgrimage", "Medinan", 78, 332),
    SurahSummary(23, "سُورَةُ المُؤۡمِنُونَ", "Al-Muminoon", "The Believers", "Meccan", 118, 342),
    SurahSummary(24, "سُورَةُ النُّورِ", "An-Noor", "The Light", "Medinan", 64, 350),
    SurahSummary(25, "سُورَةُ الفُرۡقَانِ", "Al-Furqaan", "The Criterion", "Meccan", 77, 359),
    SurahSummary(26, "سُورَةُ الشُّعَرَاءِ", "Ash-Shu'araa", "The Poets", "Meccan", 227, 367),
    SurahSummary(27, "سُورَةُ النَّمۡلِ", "An-Naml", "The Ant", "Meccan", 93, 377),
    SurahSummary(28, "سُورَةُ القَصَصِ", "Al-Qasas", "The Stories", "Meccan", 88, 385),
    SurahSummary(29, "سُورَةُ العَنكَبُوتِ", "Al-Ankaboot", "The Spider", "Meccan", 69, 396),
    SurahSummary(30, "سُورَةُ الرُّومِ", "Ar-Room", "The Romans", "Meccan", 60, 404),
    SurahSummary(31, "سُورَةُ لُقۡمَانَ", "Luqman", "Luqman", "Meccan", 34, 411),
    SurahSummary(32, "سُورَةُ السَّجۡدَةِ", "As-Sajda", "The Prostration", "Meccan", 30, 415),
    SurahSummary(33, "سُورَةُ الأَحۡزَابِ", "Al-Ahzaab", "The Clans", "Medinan", 73, 418),
    SurahSummary(34, "سُورَةُ سَبَإٍ", "Saba", "Sheba", "Meccan", 54, 428),
    SurahSummary(35, "سُورَةُ فَاطِرٍ", "Faatir", "The Originator", "Meccan", 45, 434),
    SurahSummary(36, "سُورَةُ يسٓ", "Yaseen", "Yaseen", "Meccan", 83, 440),
    SurahSummary(37, "سُورَةُ الصَّافَّاتِ", "As-Saaffaat", "Those Drawn Up in Ranks", "Meccan", 182, 446),
    SurahSummary(38, "سُورَةُ صٓ", "Saad", "The Letter Saad", "Meccan", 88, 453),
    SurahSummary(39, "سُورَةُ الزُّمَرِ", "Az-Zumar", "The Groups", "Meccan", 75, 458),
    SurahSummary(40, "سُورَةُ غَافِرٍ", "Ghafir", "The Forgiver", "Meccan", 85, 467),
    SurahSummary(41, "سُورَةُ فُصِّلَتۡ", "Fussilat", "Explained in Detail", "Meccan", 54, 477),
    SurahSummary(42, "سُورَةُ الشُّورَىٰ", "Ash-Shura", "Consultation", "Meccan", 53, 483),
    SurahSummary(43, "سُورَةُ الزُّخۡرُفِ", "Az-Zukhruf", "Ornaments of Gold", "Meccan", 89, 489),
    SurahSummary(44, "سُورَةُ الدُّخَانِ", "Ad-Dukhaan", "The Smoke", "Meccan", 59, 496),
    SurahSummary(45, "سُورَةُ الجَاثِيَةِ", "Al-Jaathiya", "Crouching", "Meccan", 37, 499),
    SurahSummary(46, "سُورَةُ الأَحۡقَافِ", "Al-Ahqaf", "The Dunes", "Meccan", 35, 502),
    SurahSummary(47, "سُورَةُ مُحَمَّدٍ", "Muhammad", "Muhammad", "Medinan", 38, 507),
    SurahSummary(48, "سُورَةُ الفَتۡحِ", "Al-Fath", "The Victory", "Medinan", 29, 511),
    SurahSummary(49, "سُورَةُ الحُجُرَاتِ", "Al-Hujuraat", "The Inner Apartments", "Medinan", 18, 515),
    SurahSummary(50, "سُورَةُ قٓ", "Qaaf", "The Letter Qaaf", "Meccan", 45, 518),
    SurahSummary(51, "سُورَةُ الذَّارِيَاتِ", "Adh-Dhaariyat", "The Winnowing Winds", "Meccan", 60, 520),
    SurahSummary(52, "سُورَةُ الطُّورِ", "At-Tur", "The Mount", "Meccan", 49, 523),
    SurahSummary(53, "سُورَةُ النَّجۡمِ", "An-Najm", "The Star", "Meccan", 62, 526),
    SurahSummary(54, "سُورَةُ القَمَرِ", "Al-Qamar", "The Moon", "Meccan", 55, 528),
    SurahSummary(55, "سُورَةُ الرَّحۡمَٰنِ", "Ar-Rahmaan", "The Beneficent", "Medinan", 78, 531),
    SurahSummary(56, "سُورَةُ الوَاقِعَةِ", "Al-Waaqia", "The Inevitable", "Meccan", 96, 534),
    SurahSummary(57, "سُورَةُ الحَدِيدِ", "Al-Hadid", "The Iron", "Medinan", 29, 537),
    SurahSummary(58, "سُورَةُ المُجَادِلَةِ", "Al-Mujaadila", "The Pleading Woman", "Medinan", 22, 542),
    SurahSummary(59, "سُورَةُ الحَشۡرِ", "Al-Hashr", "The Exile", "Medinan", 24, 545),
    SurahSummary(60, "سُورَةُ المُمۡتَحَنَةِ", "Al-Mumtahana", "She that is to be examined", "Medinan", 13, 549),
    SurahSummary(61, "سُورَةُ الصَّفِّ", "As-Saff", "The Ranks", "Medinan", 14, 551),
    SurahSummary(62, "سُورَةُ الجُمُعَةِ", "Al-Jumu'a", "Friday", "Medinan", 11, 553),
    SurahSummary(63, "سُورَةُ المُنَافِقُونَ", "Al-Munaafiqoon", "The Hypocrites", "Medinan", 11, 554),
    SurahSummary(64, "سُورَةُ التَّغَابُنِ", "At-Taghaabun", "Mutual Disillusion", "Medinan", 18, 556),
    SurahSummary(65, "سُورَةُ الطَّلَاقِ", "At-Talaaq", "Divorce", "Medinan", 12, 558),
    SurahSummary(66, "سُورَةُ التَّحۡرِيمِ", "At-Tahrim", "The Prohibition", "Medinan", 12, 560),
    SurahSummary(67, "سُورَةُ المُلۡكِ", "Al-Mulk", "The Sovereignty", "Meccan", 30, 562),
    SurahSummary(68, "سُورَةُ القَلَمِ", "Al-Qalam", "The Pen", "Meccan", 52, 564),
    SurahSummary(69, "سُورَةُ الحَاقَّةِ", "Al-Haaqqa", "The Reality", "Meccan", 52, 566),
    SurahSummary(70, "سُورَةُ المَعَارِجِ", "Al-Ma'aarij", "The Ascending Stairways", "Meccan", 44, 568),
    SurahSummary(71, "سُورَةُ نُوحٍ", "Nooh", "Noah", "Meccan", 28, 570),
    SurahSummary(72, "سُورَةُ الجِنِّ", "Al-Jinn", "The Jinn", "Meccan", 28, 572),
    SurahSummary(73, "سُورَةُ المُزَّمِّلِ", "Al-Muzzammil", "The Enshrouded One", "Meccan", 20, 574),
    SurahSummary(74, "سُورَةُ المُدَّثِّرِ", "Al-Muddaththir", "The Cloaked One", "Meccan", 56, 575),
    SurahSummary(75, "سُورَةُ القِيَامَةِ", "Al-Qiyaama", "The Resurrection", "Meccan", 40, 577),
    SurahSummary(76, "سُورَةُ الإِنسَانِ", "Al-Insaan", "Man", "Medinan", 31, 578),
    SurahSummary(77, "سُورَةُ المُرۡسَلَاتِ", "Al-Mursalaat", "The Emissaries", "Meccan", 50, 580),
    SurahSummary(78, "سُورَةُ النَّبَإِ", "An-Naba", "The Announcement", "Meccan", 40, 582),
    SurahSummary(79, "سُورَةُ النَّازِعَاتِ", "An-Naazi'aat", "Those Who Drag Forth", "Meccan", 46, 583),
    SurahSummary(80, "سُورَةُ عَبَسَ", "Abasa", "He Frowned", "Meccan", 42, 585),
    SurahSummary(81, "سُورَةُ التَّكۡوِيرِ", "At-Takwir", "The Overthrowing", "Meccan", 29, 586),
    SurahSummary(82, "سُورَةُ الانفِطَارِ", "Al-Infitaar", "The Cleaving", "Meccan", 19, 587),
    SurahSummary(83, "سُورَةُ المُطَفِّفِينَ", "Al-Mutaffifin", "Defrauding", "Meccan", 36, 587),
    SurahSummary(84, "سُورَةُ الانشِقَاقِ", "Al-Inshiqaaq", "The Splitting Open", "Meccan", 25, 589),
    SurahSummary(85, "سُورَةُ البُرُوجِ", "Al-Burooj", "The Constellations", "Meccan", 22, 590),
    SurahSummary(86, "سُورَةُ الطَّارِقِ", "At-Taariq", "The Morning Star", "Meccan", 17, 591),
    SurahSummary(87, "سُورَةُ الأَعۡلَىٰ", "Al-A'laa", "The Most High", "Meccan", 19, 591),
    SurahSummary(88, "سُورَةُ الغَاشِيَةِ", "Al-Ghaashiya", "The Overwhelming", "Meccan", 26, 592),
    SurahSummary(89, "سُورَةُ الفَجۡرِ", "Al-Fajr", "The Dawn", "Meccan", 30, 593),
    SurahSummary(90, "سُورَةُ البَلَدِ", "Al-Balad", "The City", "Meccan", 20, 594),
    SurahSummary(91, "سُورَةُ الشَّمۡسِ", "Ash-Shams", "The Sun", "Meccan", 15, 595),
    SurahSummary(92, "سُورَةُ اللَّيۡلِ", "Al-Lail", "The Night", "Meccan", 21, 595),
    SurahSummary(93, "سُورَةُ الضُّحَىٰ", "Ad-Dhuhaa", "The Morning Hours", "Meccan", 11, 596),
    SurahSummary(94, "سُورَةُ الشَّرۡحِ", "Ash-Sharh", "The Consolation", "Meccan", 8, 596),
    SurahSummary(95, "سُورَةُ التِّينِ", "At-Tin", "The Fig", "Meccan", 8, 597),
    SurahSummary(96, "سُورَةُ العَلَقِ", "Al-Alaq", "The Clot", "Meccan", 19, 597),
    SurahSummary(97, "سُورَةُ القَدۡرِ", "Al-Qadr", "The Power", "Meccan", 5, 598),
    SurahSummary(98, "سُورَةُ البَيِّنَةِ", "Al-Bayyina", "The Evidence", "Medinan", 8, 598),
    SurahSummary(99, "سُورَةُ الزَّلۡزَلَةِ", "Az-Zalzala", "The Earthquake", "Medinan", 8, 599),
    SurahSummary(100, "سُورَةُ العَادِيَاتِ", "Al-Aadiyaat", "The Chargers", "Meccan", 11, 599),
    SurahSummary(101, "سُورَةُ القَارِعَةِ", "Al-Qaari'a", "The Calamity", "Meccan", 11, 600),
    SurahSummary(102, "سُورَةُ التَّكَاثُرِ", "At-Takaathur", "Competition", "Meccan", 8, 600),
    SurahSummary(103, "سُورَةُ العَصۡرِ", "Al-Asr", "The Declining Day", "Meccan", 3, 601),
    SurahSummary(104, "سُورَةُ الهُمَزَةِ", "Al-Humaza", "The Traducer", "Meccan", 9, 601),
    SurahSummary(105, "سُورَةُ الفِيلِ", "Al-Fil", "The Elephant", "Meccan", 5, 601),
    SurahSummary(106, "سُورَةُ قُرَيۡشٍ", "Quraish", "Quraish", "Meccan", 4, 602),
    SurahSummary(107, "سُورَةُ المَاعُونِ", "Al-Maa'un", "Almsgiving", "Meccan", 7, 602),
    SurahSummary(108, "سُورَةُ الكَوۡثَرِ", "Al-Kawthar", "Abundance", "Meccan", 3, 602),
    SurahSummary(109, "سُورَةُ الكَافِرُونَ", "Al-Kaafiroon", "The Disbelievers", "Meccan", 6, 603),
    SurahSummary(110, "سُورَةُ النَّصۡرِ", "An-Nasr", "Divine Support", "Medinan", 3, 603),
    SurahSummary(111, "سُورَةُ المَسَدِ", "Al-Masad", "The Palm Fibre", "Meccan", 5, 603),
    SurahSummary(112, "سُورَةُ الإِخۡلَاصِ", "Al-Ikhlaas", "Sincerity", "Meccan", 4, 604),
    SurahSummary(113, "سُورَةُ الفَلَقِ", "Al-Falaq", "The Dawn", "Meccan", 5, 604),
    SurahSummary(114, "سُورَةُ النَّاسِ", "An-Naas", "Mankind", "Meccan", 6, 604),
  )

  fun findSurahForPage(page: Int): Int {
    val p = page.coerceIn(1, 604)
    return all114Surahs.lastOrNull { it.startPage <= p }?.number ?: 1
  }

  fun juzStartSurah(juz: Int): Int {
    val starts = listOf(
      1, 2, 2, 3, 4, 4, 5, 6, 7, 8,
      9, 11, 12, 15, 17, 18, 21, 23, 25, 27,
      29, 33, 36, 39, 41, 46, 51, 58, 67, 78,
    )
    return starts.getOrElse(juz.coerceIn(1, 30) - 1) { 1 }
  }
}
