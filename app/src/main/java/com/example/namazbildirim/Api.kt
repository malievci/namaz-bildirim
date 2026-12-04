package com.example.namazbildirim

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

data class Konum(val ilceId: String, val ad: String)

// saatler: İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı sırasıyla "HH:mm"
data class Gun(val tarih: LocalDate, val saatler: List<String>)

object Api {
    private const val BASE = "https://ezanvakti.emushaf.net/"
    private const val YEDEK = "https://api.aladhan.com/v1/calendarByCity"
    private const val ULKE = "2"
    private val TARIH = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val ANAHTAR = listOf("Imsak", "Gunes", "Ogle", "Ikindi", "Aksam", "Yatsi")

    val VAKIT_ADLARI = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")

    private fun istek(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        try {
            if (c.responseCode != 200) throw RuntimeException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun JSONObject.al(a: String, b: String): String =
        if (has(a)) getString(a) else optString(b)

    fun sehirler(): List<Pair<String, String>> {
        val a = JSONArray(istek(BASE + "sehirler/$ULKE"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Pair(o.al("SehirID", "sehirID"), o.al("SehirAdi", "sehirAdi"))
        }
    }

    fun ilceler(sehirId: String): List<Pair<String, String>> {
        val a = JSONArray(istek(BASE + "ilceler/$sehirId"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Pair(o.al("IlceID", "ilceID"), o.al("IlceAdi", "ilceAdi"))
        }
    }

    private fun ayristir(metin: String): List<Gun> {
        val a = JSONArray(metin)
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Gun(
                tarih = LocalDate.parse(o.al("MiladiTarihKisa", "Miladi"), TARIH),
                saatler = ANAHTAR.map { k -> o.getString(k) }
            )
        }
    }

    private fun dosya(ctx: Context, ilceId: String) = File(ctx.filesDir, "vakit_$ilceId.json")

    fun onbellekOku(ctx: Context, ilceId: String): List<Gun>? =
        runCatching { ayristir(dosya(ctx, ilceId).readText()) }.getOrNull()

    // Bugün listede olmalı ve son veri en az 7 gün ileriyi kapsamalı
    private fun taze(g: List<Gun>): Boolean {
        if (g.isEmpty()) return false
        val b = LocalDate.now()
        return g.any { it.tarih == b } && g.maxOf { it.tarih } >= b.plusDays(7)
    }

    private fun saat(s: String): String = s.substringBefore(" ")

    // Yedek kaynak: Aladhan, yöntem 13 = Diyanet İşleri Başkanlığı. İl adıyla çalışır.
    // Çıktı, ana kaynağın biçimine çevrilir; böylece önbellek ve ayrıştırma ortak kalır.
    private fun yedekIndir(ilAd: String): String {
        val ay = YearMonth.now()
        val satirlar = JSONArray()
        for (k in 0..1) {
            val m = ay.plusMonths(k.toLong())
            val url = "$YEDEK?city=${URLEncoder.encode(ilAd, "UTF-8")}&country=Turkey" +
                "&method=13&month=${m.monthValue}&year=${m.year}"
            val veri = JSONObject(istek(url)).getJSONArray("data")
            for (i in 0 until veri.length()) {
                val d = veri.getJSONObject(i)
                val tarih = d.getJSONObject("date").getJSONObject("gregorian").getString("date")
                val t = d.getJSONObject("timings")
                satirlar.put(
                    JSONObject()
                        .put("MiladiTarihKisa", tarih.replace('-', '.'))
                        .put("Imsak", saat(t.getString("Fajr")))
                        .put("Gunes", saat(t.getString("Sunrise")))
                        .put("Ogle", saat(t.getString("Dhuhr")))
                        .put("Ikindi", saat(t.getString("Asr")))
                        .put("Aksam", saat(t.getString("Maghrib")))
                        .put("Yatsi", saat(t.getString("Isha")))
                )
            }
        }
        return satirlar.toString()
    }

    // Süresi dolmadıysa internete çıkmaz. Dolduysa indirir.
    // Ana kaynak çalışmazsa yedek kaynağa geçer. İkisi de yoksa eski veriyi gösterir.
    fun getir(ctx: Context, ilceId: String, zorla: Boolean, konumAd: String = ""): Pair<List<Gun>, Boolean> {
        val f = dosya(ctx, ilceId)
        val kayit = onbellekOku(ctx, ilceId)
        if (!zorla && kayit != null && taze(kayit)) return Pair(kayit, false)
        return try {
            val metin = try {
                istek(BASE + "vakitler/$ilceId")
            } catch (e: Exception) {
                if (konumAd.isEmpty()) throw e
                yedekIndir(konumAd.substringBefore(" / "))
            }
            val g = ayristir(metin)
            f.writeText(metin)
            Pair(g, false)
        } catch (e: Exception) {
            if (kayit != null) Pair(kayit, true) else throw e
        }
    }

    fun onbellekSil(ctx: Context, ilceId: String) {
        dosya(ctx, ilceId).delete()
    }
}
