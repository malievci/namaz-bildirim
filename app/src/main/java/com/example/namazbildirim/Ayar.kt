package com.example.namazbildirim

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object Ayar {
    fun p(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences("namaz_ayar", Context.MODE_PRIVATE)

    private fun yaz(ctx: Context, blok: SharedPreferences.Editor.() -> Unit) {
        p(ctx).edit().apply(blok).apply()
    }

    fun konumlar(ctx: Context): MutableList<Konum> {
        val a = JSONArray(p(ctx).getString("konumlar", "[]") ?: "[]")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Konum(o.getString("ilceId"), o.getString("ad"))
        }.toMutableList()
    }

    fun konumlariYaz(ctx: Context, liste: List<Konum>) {
        val a = JSONArray()
        liste.forEach { a.put(JSONObject().put("ilceId", it.ilceId).put("ad", it.ad)) }
        yaz(ctx) { putString("konumlar", a.toString()) }
    }

    fun aktifId(ctx: Context): String? = p(ctx).getString("aktif", null)

    fun aktifYaz(ctx: Context, id: String?) {
        yaz(ctx) { putString("aktif", id) }
    }

    fun tema(ctx: Context): String = p(ctx).getString("tema", "sistem") ?: "sistem"

    fun temaYaz(ctx: Context, v: String) {
        yaz(ctx) { putString("tema", v) }
    }

    fun yazi(ctx: Context): Int = p(ctx).getInt("yazi", 1)

    fun yaziYaz(ctx: Context, v: Int) {
        yaz(ctx) { putInt("yazi", v) }
    }

    fun onceDk(ctx: Context): Int = p(ctx).getInt("onceDk", 10)

    fun onceDkYaz(ctx: Context, v: Int) {
        yaz(ctx) { putInt("onceDk", v) }
    }

    fun titresim(ctx: Context): Boolean = p(ctx).getBoolean("titresim", true)

    fun titresimYaz(ctx: Context, v: Boolean) {
        yaz(ctx) { putBoolean("titresim", v) }
    }

    fun sade(ctx: Context): Boolean = p(ctx).getBoolean("sade", false)

    fun sadeYaz(ctx: Context, v: Boolean) {
        yaz(ctx) { putBoolean("sade", v) }
    }

    fun kalici(ctx: Context): Boolean = p(ctx).getBoolean("kalici", false)

    fun kaliciYaz(ctx: Context, v: Boolean) {
        yaz(ctx) { putBoolean("kalici", v) }
    }

    // "otomatik" (Hicri takvime göre), "acik" veya "kapali"
    fun ramazanModu(ctx: Context): String = p(ctx).getString("ramazan", "otomatik") ?: "otomatik"

    fun ramazanYaz(ctx: Context, v: String) {
        yaz(ctx) { putString("ramazan", v) }
    }
}
