package com.example.namazbildirim

import android.app.Activity
import android.content.Context
import android.app.AlertDialog
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

object DuaDeposu {
    data class Dua(val id: Long, val baslik: String, val metin: String, val favori: Boolean)

    fun liste(ctx: Context): MutableList<Dua> {
        val a = JSONArray(Ayar.p(ctx).getString("dualar", "[]") ?: "[]")
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Dua(o.getLong("id"), o.getString("baslik"), o.getString("metin"), o.getBoolean("favori"))
        }.toMutableList()
    }

    fun yaz(ctx: Context, liste: List<Dua>) {
        val a = JSONArray()
        liste.forEach {
            a.put(JSONObject().put("id", it.id).put("baslik", it.baslik)
                .put("metin", it.metin).put("favori", it.favori))
        }
        Ayar.p(ctx).edit().putString("dualar", a.toString()).apply()
    }
}

class DuaActivity : Activity() {
    private lateinit var kutu: LinearLayout
    private var karanlik = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        karanlik = when (Ayar.tema(this)) {
            "koyu" -> true
            "acik" -> false
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val kok = ScrollView(this)
        kok.setBackgroundColor(renk(0xFFF4F7F4, 0xFF121512))
        kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        kok.addView(kutu)
        setContentView(kok)
        listele()
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun renk(acik: Long, koyu: Long): Int = (if (karanlik) koyu else acik).toInt()

    private fun metin(t: String, boyut: Float, r: Int, kalin: Boolean = false): TextView =
        TextView(this).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, boyut)
            setTextColor(r)
            if (kalin) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(2))
        }

    private fun listele() {
        kutu.removeAllViews()
        kutu.addView(metin("Dualar", 22f, renk(0xFF1B5E20, 0xFF66BB6A), true))
        kutu.addView(Button(this).apply {
            text = "+ Yeni dua"
            setAllCaps(false)
            setOnClickListener { duaDialog(null) }
        })
        val liste = DuaDeposu.liste(this)
            .sortedWith(compareByDescending<DuaDeposu.Dua> { it.favori }.thenByDescending { it.id })
        if (liste.isEmpty()) {
            kutu.addView(metin("Henüz dua eklenmedi. Yukarıdan yeni dua ekleyebilirsin.", 14f,
                renk(0xFF777777, 0xFF9AA39A)))
        }
        for (d in liste) kutu.addView(kartOlustur(d))
    }

    private fun kartOlustur(d: DuaDeposu.Dua): LinearLayout {
        val kart = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackground(GradientDrawable().apply {
                setColor(renk(0xFFFFFFFF, 0xFF1E241F))
                setCornerRadius(dp(12).toFloat())
            })
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(12)) }
            setOnClickListener { duaDialog(d) }
        }
        val ustSatir = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ustSatir.addView(
            metin(d.baslik, 16f, renk(0xFF1B5E20, 0xFF66BB6A), true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        ustSatir.addView(Button(this).apply {
            text = if (d.favori) "★" else "☆"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(renk(0xFFB8962E, 0xFFD4AF37))
            setBackgroundColor(0)
            setOnClickListener {
                val l = DuaDeposu.liste(this@DuaActivity)
                val i = l.indexOfFirst { it.id == d.id }
                if (i >= 0) {
                    l[i] = l[i].copy(favori = !l[i].favori)
                    DuaDeposu.yaz(this@DuaActivity, l)
                }
                listele()
            }
        })
        kart.addView(ustSatir)
        kart.addView(metin(d.metin, 14f, renk(0xFF222222, 0xFFE6ECE6)).apply {
            setMaxLines(3)
            setEllipsize(TextUtils.TruncateAt.END)
        })
        return kart
    }

    private fun duaDialog(mevcut: DuaDeposu.Dua?) {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        val baslikEt = EditText(this).apply {
            hint = "Başlık"
            setText(mevcut?.baslik ?: "")
            setTextColor(renk(0xFF222222, 0xFFE6ECE6))
        }
        val govdeEt = EditText(this).apply {
            hint = "Dua metni"
            setText(mevcut?.metin ?: "")
            setMinLines(4)
            setTextColor(renk(0xFF222222, 0xFFE6ECE6))
        }
        form.addView(baslikEt)
        form.addView(govdeEt)

        val builder = AlertDialog.Builder(this)
            .setTitle(if (mevcut == null) "Yeni dua" else "Dua")
            .setView(form)
            .setPositiveButton("Kaydet") { _, _ ->
                val b = baslikEt.text.toString().trim()
                val m = govdeEt.text.toString().trim()
                if (b.isNotEmpty()) {
                    val liste = DuaDeposu.liste(this)
                    if (mevcut == null) {
                        liste.add(DuaDeposu.Dua(System.currentTimeMillis(), b, m, false))
                    } else {
                        val i = liste.indexOfFirst { it.id == mevcut.id }
                        if (i >= 0) liste[i] = mevcut.copy(baslik = b, metin = m)
                    }
                    DuaDeposu.yaz(this, liste)
                    listele()
                }
            }
            .setNegativeButton("Vazgeç", null)
        if (mevcut != null) {
            builder.setNeutralButton("Sil") { _, _ ->
                val liste = DuaDeposu.liste(this)
                liste.removeAll { it.id == mevcut.id }
                DuaDeposu.yaz(this, liste)
                listele()
            }
        }
        builder.show()
    }
}
