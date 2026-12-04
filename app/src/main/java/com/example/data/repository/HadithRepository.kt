package com.example.data.repository

import com.example.data.model.AdhkarAndHadithCatalog
import com.example.data.model.HadithItem
import com.example.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

class HadithRepository {
  suspend fun fetchNawawiHadiths(): List<HadithItem> =
    withContext(Dispatchers.IO) {
      try {
        val araReq =
          Request.Builder()
            .url("https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-nawawi.min.json")
            .build()
        val engReq =
          Request.Builder()
            .url("https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/eng-nawawi.min.json")
            .build()

        val araBody =
          NetworkModule.okHttpClient.newCall(araReq).execute().use { res ->
            if (res.isSuccessful) res.body?.string() else null
          }
        val engBody =
          NetworkModule.okHttpClient.newCall(engReq).execute().use { res ->
            if (res.isSuccessful) res.body?.string() else null
          }

        if (araBody == null || engBody == null) {
          return@withContext AdhkarAndHadithCatalog.hadiths
        }

        val araArr = JSONObject(araBody).optJSONArray("hadiths") ?: return@withContext AdhkarAndHadithCatalog.hadiths
        val engArr = JSONObject(engBody).optJSONArray("hadiths") ?: return@withContext AdhkarAndHadithCatalog.hadiths
        val engMap = HashMap<Int, String>(engArr.length())
        for (i in 0 until engArr.length()) {
          val obj = engArr.optJSONObject(i) ?: continue
          engMap[obj.optInt("hadithnumber")] = obj.optString("text")
        }

        val list = ArrayList<HadithItem>(araArr.length())
        for (i in 0 until araArr.length()) {
          val obj = araArr.optJSONObject(i) ?: continue
          val num = obj.optInt("hadithnumber", i + 1)
          val textAr = obj.optString("text")
          if (textAr.isBlank()) continue
          list.add(
            HadithItem(
              id = "nawawi_$num",
              collectionAr = "الأربعون النووية",
              collectionEn = "40 Hadith Nawawi",
              narratorAr = "الحديث رقم $num",
              narratorEn = "Hadith #$num",
              textArabic = textAr,
              textEnglish = engMap[num].orEmpty(),
              reference = "الأربعون النووية #$num",
              grade = "Sahih / Authentic",
            )
          )
        }
        if (list.isNotEmpty()) list else AdhkarAndHadithCatalog.hadiths
      } catch (_: Exception) {
        AdhkarAndHadithCatalog.hadiths
      }
    }
}
