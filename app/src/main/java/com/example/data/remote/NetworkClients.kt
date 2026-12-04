package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class SurahListResponse(val code: Int, val status: String, val data: List<SurahDto>?)

data class SurahDto(
  val number: Int,
  val name: String,
  val englishName: String,
  val englishNameTranslation: String,
  val numberOfAyahs: Int,
  val revelationType: String,
)

data class MultiEditionSurahResponse(
  val code: Int,
  val status: String,
  val data: List<SurahEditionDataDto>?,
)

data class SurahEditionDataDto(
  val number: Int,
  val name: String,
  val englishName: String,
  val ayahs: List<AyahDto>?,
)

data class AyahDto(
  val number: Int,
  val text: String,
  val numberInSurah: Int,
  val juz: Int = 1,
  val page: Int = 1,
  val surah: SurahDto? = null,
  val audio: String? = null,
  val audioSecondary: List<String>? = null,
)

data class SingleEditionCollectionResponse(
  val code: Int,
  val status: String,
  val data: CollectionDataDto?,
)

data class CollectionDataDto(val number: Int? = null, val ayahs: List<AyahDto>?)

data class SearchResponse(val code: Int, val status: String, val data: SearchDataDto?)

data class SearchDataDto(val count: Int = 0, val matches: List<SearchMatchDto>?)

data class SearchMatchDto(
  val number: Int,
  val text: String,
  val numberInSurah: Int,
  val surah: SurahDto?,
)

data class AudioEditionsResponse(
  val code: Int,
  val status: String,
  val data: List<AudioEditionDto>?,
)

data class AudioEditionDto(
  val identifier: String,
  val language: String,
  val name: String,
  val englishName: String,
  val format: String,
  val type: String,
)

interface AlQuranApi {
  @GET("surah") suspend fun getAllSurahs(): SurahListResponse

  @GET("surah/{number}/{edition}")
  suspend fun getSurahByEdition(
    @Path("number") surahNumber: Int,
    @Path("edition") edition: String,
  ): SingleEditionCollectionResponse

  @GET("surah/{number}/editions/{editions}")
  suspend fun getSurahMultiEdition(
    @Path("number") surahNumber: Int,
    @Path("editions") editions: String,
  ): MultiEditionSurahResponse

  @GET("juz/{juz}/quran-uthmani")
  suspend fun getJuz(@Path("juz") juz: Int): SingleEditionCollectionResponse

  @GET("page/{page}/quran-uthmani")
  suspend fun getPage(@Path("page") page: Int): SingleEditionCollectionResponse

  @GET("search/{keyword}/all/{edition}")
  suspend fun searchQuran(
    @Path("keyword") keyword: String,
    @Path("edition") edition: String = "quran-uthmani",
  ): SearchResponse

  @GET("edition")
  suspend fun getAudioEditions(
    @Query("format") format: String = "audio",
    @Query("type") type: String = "versebyverse",
  ): AudioEditionsResponse
}

data class AlAdhanTimingsResponse(val code: Int, val data: AlAdhanDataDto?)

data class AlAdhanDataDto(val timings: AlAdhanTimingsDto?)

data class AlAdhanTimingsDto(
  @Json(name = "Fajr") val fajr: String,
  @Json(name = "Sunrise") val sunrise: String,
  @Json(name = "Dhuhr") val dhuhr: String,
  @Json(name = "Asr") val asr: String,
  @Json(name = "Maghrib") val maghrib: String,
  @Json(name = "Isha") val isha: String,
  @Json(name = "Imsak") val imsak: String? = null,
)

interface AlAdhanApi {
  @GET("timings/{timestamp}")
  suspend fun getTimings(
    @Path("timestamp") unixSeconds: Long,
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("method") method: Int,
    @Query("school") school: Int,
  ): AlAdhanTimingsResponse
}

object NetworkModule {
  val okHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .addInterceptor(com.example.data.api.ApiSystemRegistry.telemetryInterceptor)
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .writeTimeout(15, TimeUnit.SECONDS)
      .build()
  }

  private val moshi: Moshi by lazy {
    Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  }

  val alQuranApi: AlQuranApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.alquran.cloud/v1/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AlQuranApi::class.java)
  }

  val alAdhanApi: AlAdhanApi by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.aladhan.com/v1/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AlAdhanApi::class.java)
  }
}
