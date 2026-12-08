package com.example.namazbildirim

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

const val VERSION = "1.4.0"

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private val sayac = object : Runnable {
        override fun run() {
            sayaciGuncelle()
            ui.postDelayed(this, 1000)
        }
    }

    private val TARIH_FMT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("tr"))

    private var konumlar: MutableList<Konum> = mutableListOf()
    private var aktif: Konum? = null
    private var gunlerSon: List<Gun>? = null
    private var sonDakika = ""
    private var sonGun = ""
    private var sonPct = -1f
    private var olcek = 1f
    private var karanlik = true

    private lateinit var kok: LinearLayout
    private lateinit var konumTv: TextView
    private lateinit var noktaTv: TextView
    private lateinit var labelTv: TextView
    private lateinit var geriTv: TextView
    private lateinit var tarihTv: TextView
    private lateinit var vakitKutu: LinearLayout
    private lateinit var ilerlemeGecen: View
    private lateinit var ilerlemeKalan: View
    private lateinit var listeKutusu: LinearLayout
    private lateinit var durumTv: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Bildirim.kanallariKur(this)
        izinIste()
        konumlar = Ayar.konumlar(this)
        karanlik = karanlikMi()
        olcek = when (Ayar.yazi(this)) {
            2 -> 1.2f
            3 -> 1.4f
            else -> 1f
        }
        kurUi()
        aktifKonumSec(Ayar.aktifId(this))
        yukleAktif(false)
    }

    override fun onResume() {
        super.onResume()
        ui.removeCallbacks(sayac)
        ui.post(sayac)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(sayac)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 2) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                gpsIleKonumEkle()
            } else {
                durumTv.text = "Konum izni verilmedi. Ayarlardan izin verebilirsiniz."
            }
        }
    }

    private fun izinIste() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    // Varsayılan koyu tema. Ayarlarda "Açık" seçilirse açık palet kullanılır.
    private fun karanlikMi(): Boolean = Ayar.tema(this) != "acik"

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun renk(acik: Long, koyu: Long): Int = (if (karanlik) koyu else acik).toInt()

    private fun genis(): Boolean = resources.configuration.screenWidthDp >= 600

    private fun ramazanAktif(): Boolean = when (Ayar.ramazanModu(this)) {
        "acik" -> true
        "kapali" -> false
        else -> Hicri.ramazanMi()
    }

    private fun metin(t: String, boyut: Float, renkI: Int, kalin: Boolean = false): TextView =
        TextView(this).apply {
            text = t
            setTextSize(TypedValue.COMPLEX_UNIT_SP, boyut * olcek)
            setTextColor(renkI)
            if (kalin) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(2), 0, dp(2))
        }

    private fun kart(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        setBackground(GradientDrawable().apply {
            setColor(renk(0xFFFFFFFF, 0xFF1C1C1E))
            setCornerRadius(dp(16).toFloat())
        })
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(12)) }
    }

    private fun dugme(etiket: String, ikincil: Boolean = false, onTik: () -> Unit): Button =
        Button(this).apply {
            text = etiket
            setAllCaps(false)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f * olcek)
            setTextColor(if (ikincil) renk(0xFF222222, 0xFFFFFFFF) else 0xFFFFFFFF.toInt())
            setBackground(GradientDrawable().apply {
                setColor(if (ikincil) renk(0xFFE0E0E0, 0xFF3A3A3C) else renk(0xFFFF5A36, 0xFFFF5A36))
                setCornerRadius(dp(10).toFloat())
            })
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), dp(8), dp(4)) }
            setOnClickListener { onTik() }
        }

    // Alt çubuktaki düz düğmeler
    private fun altDugme(t: String, onTik: () -> Unit): Button = Button(this).apply {
        text = t
        setAllCaps(false)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f * olcek)
        setTextColor(renk(0xFF222222, 0xFFFFFFFF))
        setBackgroundColor(0)
        setOnClickListener { onTik() }
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun kurUi() {
        kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(renk(0xFFF4F7F4, 0xFF0E0E0F))
        }

        // Üst blok: konum (yatay kaydırmayla değişir), geri sayım, tarih, vakitler.
        // Kaydırılamayan sabit alan olduğu için dokunma olayı burada yakalanır.
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (Math.abs(vx) > Math.abs(vy) && Math.abs(vx) > 800f) {
                    konumDegistir(if (vx < 0) 1 else -1)
                }
                return true
            }
        })

        val topBlok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(20), dp(20), dp(8))
            setOnTouchListener { _, e -> gd.onTouchEvent(e) }
        }

        konumTv = metin("Konum seçilmedi", 26f, renk(0xFF222222, 0xFFFFFFFF), true).apply {
            gravity = Gravity.CENTER
        }
        topBlok.addView(konumTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        noktaTv = metin("", 10f, renk(0xFF777777, 0xFF9E9E9E)).apply { gravity = Gravity.CENTER }
        topBlok.addView(noktaTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        labelTv = metin("", 16f, renk(0xFF555555, 0xFFFFFFFF), true).apply { gravity = Gravity.CENTER }
        topBlok.addView(labelTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(20), 0, 0) })

        geriTv = metin("--:--:--", 72f, renk(0xFF222222, 0xFFFFFFFF), true).apply {
            gravity = Gravity.CENTER
            setTypeface(Typeface.DEFAULT_BOLD)
        }
        topBlok.addView(geriTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        tarihTv = metin("", 15f, renk(0xFF222222, 0xFFFFFFFF)).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackground(GradientDrawable().apply {
                setColor(0x00000000)
                setStroke(dp(2), 0xFFFF5A36.toInt())
                setCornerRadius(dp(16).toFloat())
            })
        }
        topBlok.addView(tarihTv, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(16), 0, dp(20)) })

        val ilerlemeKutu = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ilerlemeGecen = View(this).apply { setBackgroundColor(0xFFFF5A36.toInt()) }
        ilerlemeKalan = View(this).apply { setBackgroundColor(renk(0xFFDDDDDD, 0xFF3A3A3C)) }
        ilerlemeKutu.addView(ilerlemeGecen, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0f))
        ilerlemeKutu.addView(ilerlemeKalan, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        topBlok.addView(ilerlemeKutu, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(4)
        ))

        vakitKutu = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(4))
        }
        topBlok.addView(vakitKutu)

        durumTv = metin("", 14f, 0xFFB00020.toInt())
        topBlok.addView(durumTv)

        kok.addView(topBlok)

        // Aşağı kaydırılabilen gelecek günler
        listeKutusu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(16))
        }
        val kaydirma = ScrollView(this)
        kaydirma.addView(listeKutusu)
        kok.addView(kaydirma, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // Alt çubuk
        val altCubuk = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(renk(0xFFFFFFFF, 0xFF1C1C1E))
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        altCubuk.addView(altDugme("☰ Konum") { konumMenu() })
        altCubuk.addView(altDugme("📍 GPS") { gpsIleKonumEkle() })
        altCubuk.addView(altDugme("📖 Dualar") { startActivity(Intent(this, DuaActivity::class.java)) })
        altCubuk.addView(altDugme("🧭 Kıble") { startActivity(Intent(this, KibleActivity::class.java)) })
        altCubuk.addView(altDugme("⚙ Ayarlar") { ayarlariAc() })
        kok.addView(altCubuk)

        setContentView(kok)
    }

    private fun aktifKonumSec(id: String?) {
        aktif = konumlar.firstOrNull { it.ilceId == id } ?: konumlar.firstOrNull()
        Ayar.aktifYaz(this, aktif?.ilceId)
        konumTv.text = aktif?.ad ?: "Konum seçilmedi"
        val idx = konumlar.indexOfFirst { it.ilceId == aktif?.ilceId }
        noktaTv.text = if (konumlar.size < 2) "" else konumlar.indices.joinToString("  ") {
            if (it == idx) "●" else "○"
        }
    }

    // Sağa/sola kaydırmayla kayıtlı konumlar arasında geçiş (sona gelince başa döner)
    private fun konumDegistir(yon: Int) {
        if (konumlar.size < 2) return
        val i = konumlar.indexOfFirst { it.ilceId == aktif?.ilceId }.coerceAtLeast(0)
        val yeni = Math.floorMod(i + yon, konumlar.size)
        aktifKonumSec(konumlar[yeni].ilceId)
        yukleAktif(false)
    }

    private fun yukleAktif(zorla: Boolean) {
        val k = aktif
        if (k == null) {
            gunlerSon = null
            ciz()
            durumTv.text = if (konumlar.isEmpty()) "Henüz konum eklenmedi. Konum menüsünden ekleyin." else ""
            return
        }
        durumTv.text = "Yükleniyor..."
        val ctx = applicationContext
        Thread {
            val sonuc = runCatching {
                val (g, eski) = Api.getir(ctx, k.ilceId, zorla, k.ad)
                Zamanlayici.planla(ctx, k, g)
                Pair(g, eski)
            }
            runOnUiThread {
                sonuc.onSuccess { (g, eski) ->
                    gunlerSon = g
                    durumTv.text = if (eski) "Çevrimdışı: son kaydedilen vakitler gösteriliyor." else ""
                    ciz()
                }.onFailure {
                    gunlerSon = null
                    ciz()
                    durumTv.text = "Vakitler alınamadı. İnternet bağlantınızı kontrol edin."
                }
            }
        }.start()
    }

    private fun sonrakiIndeks(g: Gun, simdi: LocalDateTime): Int {
        for (i in 0..5) {
            if (LocalDateTime.of(g.tarih, LocalTime.parse(g.saatler[i])).isAfter(simdi)) return i
        }
        return -1
    }

    // Tüm günlerdeki vakitler, kronolojik sırayla: (ad, zaman)
    private fun vakitZamanlari(g: List<Gun>): List<Pair<String, LocalDateTime>> =
        g.sortedBy { it.tarih }.flatMap { gun ->
            (0..5).map { Pair(Api.VAKIT_ADLARI[it], LocalDateTime.of(gun.tarih, LocalTime.parse(gun.saatler[it]))) }
        }

    private fun hms(d: Duration): String {
        val s = maxOf(0L, d.seconds)
        return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
    }

    private fun ilerlemeAyarla(p: Float) {
        if (Math.abs(p - sonPct) < 0.001f) return
        sonPct = p
        val oran = p.coerceIn(0.001f, 0.999f)
        ilerlemeGecen.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, oran)
        ilerlemeKalan.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f - oran)
    }

    // Günün vakitleri satırı: geçen soluk, sıradaki turuncu
    private fun vakitSatiri(g: Gun, sonrakiIdx: Int, simdi: LocalDateTime, ramazan: Boolean) {
        vakitKutu.removeAllViews()
        for (i in 0..5) {
            val aktifVakit = i == sonrakiIdx
            val zaman = LocalDateTime.of(g.tarih, LocalTime.parse(g.saatler[i]))
            val ad = when {
                ramazan && i == 0 -> "Sahur"
                ramazan && i == 4 -> "İftar"
                else -> Api.VAKIT_ADLARI[i]
            }
            val renkAd = if (aktifVakit) 0xFFFF5A36.toInt() else renk(0xFF777777, 0xFF9E9E9E)
            val renkSaat = if (aktifVakit) 0xFFFF5A36.toInt() else renk(0xFF222222, 0xFFFFFFFF)
            val kolon = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                if (zaman.isBefore(simdi)) alpha = 0.45f
            }
            kolon.addView(metin(ad, 12f, renkAd, aktifVakit).apply { gravity = Gravity.CENTER })
            kolon.addView(metin(g.saatler[i], 16f, renkSaat, true).apply { gravity = Gravity.CENTER })
            vakitKutu.addView(kolon, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    // Bir gün için kart (yarından itibaren)
    private fun gunKarti(gun: Gun): LinearLayout {
        val kutu = kart()
        kutu.addView(metin(gun.tarih.format(TARIH_FMT), 15f, 0xFFFF5A36.toInt(), true))
        for (i in 0..5) {
            val satir = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, dp(4))
            }
            satir.addView(metin(Api.VAKIT_ADLARI[i], 15f, renk(0xFF777777, 0xFF9E9E9E)),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            satir.addView(metin(gun.saatler[i], 15f, renk(0xFF222222, 0xFFFFFFFF), true))
            kutu.addView(satir)
        }
        return kutu
    }

    private fun ciz() {
        val (hicri, ozel) = Hicri.bugun()
        tarihTv.text = LocalDate.now().format(TARIH_FMT) + "   ·   " + hicri +
            (if (ozel != null) "\n$ozel" else "")

        listeKutusu.removeAllViews()
        vakitKutu.removeAllViews()
        val g = gunlerSon
        if (g == null) {
            labelTv.text = ""
            geriTv.text = "--:--:--"
            ilerlemeAyarla(0f)
            return
        }

        val simdi = LocalDateTime.now()
        val bugun = LocalDate.now()
        val bugunSatir = g.firstOrNull { it.tarih == bugun }
        if (bugunSatir != null) {
            vakitSatiri(bugunSatir, sonrakiIndeks(bugunSatir, simdi), simdi, ramazanAktif())
        }

        if (!Ayar.sade(this)) {
            val kartlar = g.filter { it.tarih.isAfter(bugun) }.sortedBy { it.tarih }.map { gunKarti(it) }
            val kolon = if (genis()) 2 else 1
            for (grup in kartlar.chunked(kolon)) {
                val satir = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                for (k in grup) {
                    satir.addView(k, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(0, 0, if (kolon == 2) dp(6) else 0, 0)
                    })
                }
                listeKutusu.addView(satir)
            }
        }
    }

    // Her saniye: sonraki vakte geri sayım ve ilerleme. Gece yarısı ve dakika değişiminde yenilenir.
    private fun sayaciGuncelle() {
        val g = gunlerSon ?: return
        val simdi = LocalDateTime.now()
        val bugun = LocalDate.now().toString()
        if (sonGun.isNotEmpty() && bugun != sonGun) {
            sonGun = bugun
            yukleAktif(false)
            return
        }
        sonGun = bugun

        val zamanlar = vakitZamanlari(g)
        val sonraki = zamanlar.firstOrNull { it.second.isAfter(simdi) }
        val onceki = zamanlar.lastOrNull { !it.second.isAfter(simdi) }

        if (sonraki == null) {
            labelTv.text = "Sonraki vakit verisi yok, yenileyin"
            geriTv.text = "--:--:--"
            ilerlemeAyarla(0f)
        } else {
            labelTv.text = "Sonraki vakte kalan süre · ${sonraki.first}"
            geriTv.text = hms(Duration.between(simdi, sonraki.second))
            val pct = if (onceki == null) 0f else {
                val toplam = Duration.between(onceki.second, sonraki.second).seconds.toFloat()
                val gecen = Duration.between(onceki.second, simdi).seconds.toFloat()
                if (toplam <= 0f) 0f else (gecen / toplam).coerceIn(0f, 1f)
            }
            ilerlemeAyarla(pct)
        }

        val dk = "${simdi.hour}:${simdi.minute}"
        if (dk != sonDakika) {
            sonDakika = dk
            ciz()
        }
    }

    private fun konumMenu() {
        val secenekler = konumlar.map { it.ad } +
            listOf("+ Konum ekle", "📍 GPS ile konum ekle", "Yenile", "Konumu sil")
        AlertDialog.Builder(this)
            .setTitle("Konum")
            .setItems(secenekler.toTypedArray()) { _, i ->
                if (i < konumlar.size) {
                    aktifKonumSec(konumlar[i].ilceId)
                    yukleAktif(false)
                } else {
                    when (i - konumlar.size) {
                        0 -> konumEkleDialog()
                        1 -> gpsIleKonumEkle()
                        2 -> yukleAktif(true)
                        3 -> konumSil()
                    }
                }
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun konumEkleDialog() {
        durumTv.text = "İller yükleniyor..."
        Thread {
            val sonuc = runCatching { Api.sehirler() }
            runOnUiThread {
                durumTv.text = ""
                sonuc.onSuccess { liste ->
                    val adlar = liste.map { it.second }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("İl seç")
                        .setItems(adlar) { _, i -> ilceDialog(liste[i].first, liste[i].second) }
                        .setNegativeButton("Vazgeç", null)
                        .show()
                }.onFailure {
                    durumTv.text = "İller yüklenemedi. İnternet bağlantınızı kontrol edin."
                }
            }
        }.start()
    }

    private fun ilceDialog(ilId: String, ilAd: String) {
        durumTv.text = "İlçeler yükleniyor..."
        Thread {
            val sonuc = runCatching { Api.ilceler(ilId) }
            runOnUiThread {
                durumTv.text = ""
                sonuc.onSuccess { liste ->
                    if (liste.isEmpty()) {
                        durumTv.text = "Bu il için ilçe bulunamadı."
                        return@onSuccess
                    }
                    val adlar = liste.map { it.second }.toTypedArray()
                    AlertDialog.Builder(this)
                        .setTitle("$ilAd · İlçe seç")
                        .setItems(adlar) { _, i -> konumEkle(liste[i].first, "$ilAd / ${liste[i].second}") }
                        .setNegativeButton("Vazgeç", null)
                        .show()
                }.onFailure {
                    durumTv.text = "İlçeler yüklenemedi."
                }
            }
        }.start()
    }

    private fun konumEkle(ilceId: String, ad: String) {
        if (konumlar.none { it.ilceId == ilceId }) {
            konumlar.add(Konum(ilceId, ad))
            Ayar.konumlariYaz(this, konumlar)
        }
        aktifKonumSec(ilceId)
        yukleAktif(false)
    }

    private fun konumSil() {
        val k = aktif ?: return
        AlertDialog.Builder(this)
            .setMessage("\"${k.ad}\" konumu silinsin mi?")
            .setPositiveButton("Sil") { _, _ ->
                konumlar.removeAll { it.ilceId == k.ilceId }
                Ayar.konumlariYaz(this, konumlar)
                Api.onbellekSil(this, k.ilceId)
                aktifKonumSec(konumlar.firstOrNull()?.ilceId)
                yukleAktif(false)
            }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun konumIzniVar(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun gpsIleKonumEkle() {
        if (!konumIzniVar()) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                2
            )
            return
        }
        durumTv.text = "Konum alınıyor..."
        Konumcu.konumAl(this) { loc ->
            if (loc == null) {
                durumTv.text = "Konum alınamadı. GPS veya konum servisini açıp tekrar deneyin."
                return@konumAl
            }
            durumTv.text = "Adres bulunuyor..."
            val ctx = applicationContext
            Thread {
                val sonuc = runCatching { Konumcu.bul(ctx, loc.latitude, loc.longitude) }
                runOnUiThread { gpsSonucuGoster(sonuc.getOrNull()) }
            }.start()
        }
    }

    private fun gpsSonucuGoster(e: Eslesme?) {
        durumTv.text = ""
        if (e == null) {
            durumTv.text = "Adres çözümlenemedi. Listeden seçin."
            konumEkleDialog()
            return
        }
        val ilId = e.ilId
        if (ilId == null) {
            durumTv.text = "\"${e.ilAd}\" Diyanet listesinde bulunamadı. Listeden seçin."
            konumEkleDialog()
            return
        }
        val ilceId = e.ilceId
        if (ilceId == null) {
            ilceDialog(ilId, e.ilAd)
            return
        }
        val ad = "${e.ilAd} / ${e.ilceAd}"
        AlertDialog.Builder(this)
            .setTitle("Konum bulundu")
            .setMessage("$ad\n\nBu konum eklensin mi?")
            .setPositiveButton("Ekle") { _, _ -> konumEkle(ilceId, ad) }
            .setNegativeButton("Vazgeç", null)
            .show()
    }

    private fun temaAd(t: String): String = if (t == "acik") "Açık" else "Koyu"

    private fun yaziAd(v: Int): String = when (v) {
        2 -> "Büyük"
        3 -> "Çok büyük"
        else -> "Normal"
    }

    private fun onceAd(v: Int): String = if (v == 0) "Kapalı" else "$v dk"

    private fun ramazanAd(v: String): String = when (v) {
        "acik" -> "Açık"
        "kapali" -> "Kapalı"
        else -> "Otomatik"
    }

    private fun ayarlariAc() {
        val kutu = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setBackgroundColor(renk(0xFFFFFFFF, 0xFF1C1C1E))
        }
        kutu.addView(metin("Ayarlar", 20f, renk(0xFF222222, 0xFFFFFFFF), true))

        val temaSira = listOf("koyu", "acik")
        val temaB = dugme("Tema: ${temaAd(Ayar.tema(this))}", true) {}
        temaB.setOnClickListener {
            val yeni = temaSira[(temaSira.indexOf(Ayar.tema(this)) + 1) % temaSira.size]
            Ayar.temaYaz(this, yeni)
            temaB.text = "Tema: ${temaAd(yeni)}"
        }

        val yaziB = dugme("Yazı: ${yaziAd(Ayar.yazi(this))}", true) {}
        yaziB.setOnClickListener {
            val yeni = Ayar.yazi(this) % 3 + 1
            Ayar.yaziYaz(this, yeni)
            yaziB.text = "Yazı: ${yaziAd(yeni)}"
        }

        val sureler = listOf(0, 5, 10, 15, 30)
        val onceB = dugme("Önceden uyarı: ${onceAd(Ayar.onceDk(this))}", true) {}
        onceB.setOnClickListener {
            val i = sureler.indexOf(Ayar.onceDk(this))
            val yeni = sureler[(i + 1) % sureler.size]
            Ayar.onceDkYaz(this, yeni)
            onceB.text = "Önceden uyarı: ${onceAd(yeni)}"
        }

        val ramazanSira = listOf("otomatik", "acik", "kapali")
        val ramB = dugme("Ramazan modu: ${ramazanAd(Ayar.ramazanModu(this))}", true) {}
        ramB.setOnClickListener {
            val yeni = ramazanSira[(ramazanSira.indexOf(Ayar.ramazanModu(this)) + 1) % ramazanSira.size]
            Ayar.ramazanYaz(this, yeni)
            ramB.text = "Ramazan modu: ${ramazanAd(yeni)}"
        }

        val titresimCb = CheckBox(this).apply {
            text = "Titreşim"
            setTextColor(renk(0xFF222222, 0xFFFFFFFF))
            setChecked(Ayar.titresim(this@MainActivity))
            setOnCheckedChangeListener { _, c -> Ayar.titresimYaz(this@MainActivity, c) }
        }
        val kaliciCb = CheckBox(this).apply {
            text = "Kalıcı geri sayım bildirimi"
            setTextColor(renk(0xFF222222, 0xFFFFFFFF))
            setChecked(Ayar.kalici(this@MainActivity))
            setOnCheckedChangeListener { _, c ->
                Ayar.kaliciYaz(this@MainActivity, c)
                Bildirim.kaliciGuncelle(this@MainActivity)
            }
        }
        val sadeCb = CheckBox(this).apply {
            text = "Sade görünüm (gelecek günleri gizle)"
            setTextColor(renk(0xFF222222, 0xFFFFFFFF))
            setChecked(Ayar.sade(this@MainActivity))
            setOnCheckedChangeListener { _, c -> Ayar.sadeYaz(this@MainActivity, c) }
        }

        kutu.addView(temaB)
        kutu.addView(yaziB)
        kutu.addView(onceB)
        kutu.addView(ramB)
        kutu.addView(titresimCb)
        kutu.addView(kaliciCb)
        kutu.addView(sadeCb)
        kutu.addView(dugme("Uyarı testi (10 dk kala)", true) { Bildirim.testUyari(this) })
        kutu.addView(dugme("Vakit girdi testi", true) { Bildirim.testVakit(this) })

        val kaydirma = ScrollView(this)
        kaydirma.addView(kutu)

        AlertDialog.Builder(this)
            .setView(kaydirma)
            .setPositiveButton("Kapat", null)
            .setOnDismissListener { recreate() }
            .show()
    }
}
