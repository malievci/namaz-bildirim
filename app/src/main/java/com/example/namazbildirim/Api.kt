package com.example.namazbildirim

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class Konum(val ilceId: String, val ad: String)

// saatler: İmsak, Güneş, Öğle, İkindi, Akşam, Yatsı sırasıyla "HH:mm"
data class Gun(val tarih: LocalDate, val saatler: List<String>)

object Api {
    private const val BASE = "https://ezanvakti.emushaf.net/"
    private const val ULKE = "2"
    private val TARIH = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val ANAHTAR = listOf("Imsak", "Gunes", "Ogle", "Ikindi", "Aksam", "Yatsi")

    val VAKIT_ADLARI = listOf("İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı")

    private fun istek(yol: String): String {
        val c = URL(BASE + yol).openConnection() as HttpURLConnection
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
        val a = JSONArray(istek("sehirler/$ULKE"))
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Pair(o.al("SehirID", "sehirID"), o.al("SehirAdi", "sehirAdi"))
        }
    }

    fun ilceler(sehirId: String): List<Pair<String, String>> {
        val a = JSONArray(istek("ilceler/$sehirId"))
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

    // Bugün listede olmalı ve son veri en az 7 gün ileriyi kapsamalı
    private fun taze(g: List<Gun>): Boolean {
        if (g.isEmpty()) return false
        val b = LocalDate.now()
        return g.any { it.tarih == b } && g.maxOf { it.tarih } >= b.plusDays(7)
    }

    // Süresi dolmadıysa internete çıkmaz. Dolduysa indirir, internet yoksa eski veriyi verir.
    fun getir(ctx: Context, ilceId: String, zorla: Boolean): Pair<List<Gun>, Boolean> {
        val f = dosya(ctx, ilceId)
        val kayit = runCatching { ayristir(f.readText()) }.getOrNull()
        if (!zorla && kayit != null && taze(kayit)) return Pair(kayit, false)
        return try {
            val metin = istek("vakitler/$ilceId")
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
