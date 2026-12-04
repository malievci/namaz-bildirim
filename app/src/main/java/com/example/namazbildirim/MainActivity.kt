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
import android.view.Gravity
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

const val VERSION = "1.2.1"

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private val sayac = object : Runnable {
        override fun run() {
            sayaciGuncelle()
            ui.postDelayed(this, 1000)
        }
    }

    private var konumlar: MutableList<Konum> = mutableListOf()
    private var aktif: Konum? = null
    private var gunlerSon: List<Gun>? = null
    private var sonDakika = ""
    private var sonGun = ""
    private var olcek = 1f
    private var karanlik = false

    private lateinit var kok: LinearLayout
    private lateinit var ayarBtn: Button
    private lateinit var secimBtn: Button
    private lateinit var hicriTv: TextView
    private lateinit var sonrakiTv: TextView
    private lateinit var durumTv: TextView
    private lateinit var butonSatiri: LinearLayout
    private lateinit var listeKutusu: LinearLayout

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

    private fun karanlikMi(): Boolean {
        val t = Ayar.tema(this)
        if (t == "koyu") return true
        if (t == "acik") return false
        return (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun renk(acik: Long, koyu: Long): Int = (if (karanlik) koyu else acik).toInt()

    // Tablet ya da yatay ekran: listede iki kolon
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

    private fun kart(vurgu: Boolean): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(14), dp(14), dp(14))
        setBackground(GradientDrawable().apply {
            setColor(renk(0xFFFFFFFF, 0xFF1E241F))
            setCornerRadius(dp(12).toFloat())
            if (vurgu) setStroke(dp(2), renk(0xFF1B5E20, 0xFF66BB6A))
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
            setTextColor(if (ikincil) renk(0xFF222222, 0xFFE6ECE6) else 0xFFFFFFFF.toInt())
            setBackground(GradientDrawable().apply {
                setColor(if (ikincil) renk(0xFFE0E0E0, 0xFF333B34) else renk(0xFF1B5E20, 0xFF2E7D32))
                setCornerRadius(dp(8).toFloat())
            })
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dp(4), dp(8), dp(4)) }
            setOnClickListener { onTik() }
        }

    private fun ustDugme(t: String, onTik: () -> Unit): Button = Button(this).apply {
        text = t
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f * olcek)
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0)
        setOnClickListener { onTik() }
    }

    private fun kurUi() {
        kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(renk(0xFFF4F7F4, 0xFF121512))
        }

        val ust = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(renk(0xFF1B5E20, 0xFF0D3B12))
            setPadding(dp(16), dp(14), dp(8), dp(14))
        }
        ust.addView(
            metin("Namaz Vakitleri", 22f, 0xFFFFFFFF.toInt(), true),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        ust.addView(ustDugme("📖") { startActivity(Intent(this, DuaActivity::class.java)) })
        ayarBtn = ustDugme("⚙") { ayarlariAc() }
        ust.addView(ayarBtn)
        kok.addView(ust)

        val icerik = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }

        hicriTv = metin("", 14f, renk(0xFF1B5E20, 0xFF66BB6A), true)
        icerik.addView(hicriTv)

        val ozet = kart(false)
        sonrakiTv = metin("", 17f, renk(0xFF222222, 0xFFE6ECE6), true)
        ozet.addView(sonrakiTv)
        secimBtn = dugme("Konum seç ▼", true) { konumSecDialog() }
        ozet.addView(secimBtn)
        ozet.addView(dugme("📍 GPS ile konum ekle", true) { gpsIleKonumEkle() })

        butonSatiri = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        butonSatiri.addView(dugme("+ Ekle", true) { konumEkleDialog() })
        butonSatiri.addView(dugme("Yenile", true) { yukleAktif(true) })
        butonSatiri.addView(dugme("Sil") { konumSil() })
        ozet.addView(butonSatiri)

        durumTv = metin("", 14f, 0xFFB00020.toInt())
        ozet.addView(durumTv)
        icerik.addView(ozet)

        listeKutusu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        icerik.addView(listeKutusu)

        icerik.addView(
            metin("Sürüm $VERSION", 12f, renk(0xFF777777, 0xFF9AA39A)).apply { gravity = Gravity.CENTER }
        )

        val kaydirma = ScrollView(this)
        kaydirma.addView(icerik)
        kok.addView(kaydirma, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(kok)
    }

    private fun aktifKonumSec(id: String?) {
        aktif = konumlar.firstOrNull { it.ilceId == id } ?: konumlar.firstOrNull()
        Ayar.aktifYaz(this, aktif?.ilceId)
        secimBtn.text = (aktif?.ad ?: "Konum yok") + " ▼"
    }

    private fun yukleAktif(zorla: Boolean) {
        val k = aktif
        if (k == null) {
            gunlerSon = null
            ciz()
            durumTv.text = if (konumlar.isEmpty()) "Henüz konum eklenmedi. \"+ Ekle\" ile başlayın." else ""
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

    private fun tarihMetni(t: LocalDate): String = t.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    private fun ciz() {
        listeKutusu.removeAllViews()
        val (hicri, ozel) = Hicri.bugun()
        hicriTv.text = if (ozel != null) "$hicri · $ozel" else hicri

        val g = gunlerSon ?: run {
            sonrakiTv.text = ""
            return
        }
        val simdi = LocalDateTime.now()
        val bugun = LocalDate.now()
        val bugunSatir = g.firstOrNull { it.tarih == bugun }
        val sonrakiIdx = if (bugunSatir != null) sonrakiIndeks(bugunSatir, simdi) else -1
        val sade = Ayar.sade(this)
        val ramazan = ramazanAktif()
        butonSatiri.visibility = if (sade) View.GONE else View.VISIBLE

        val kartlar = mutableListOf<View>()
        for (gun in g) {
            if (gun.tarih.isBefore(bugun)) continue
            val bu = gun.tarih == bugun
            if (sade && !bu) continue

            val kutu = kart(bu)
            val baslik = (if (bu) "Bugün · " else "") + tarihMetni(gun.tarih) +
                (if (bu && Hicri.ramazanMi()) " · Ramazan" else "")
            kutu.addView(metin(baslik, 15f, renk(0xFF1B5E20, 0xFF66BB6A), true))

            for (i in 0..5) {
                val satir = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, dp(6), 0, dp(6))
                }
                val gecmis = bu && LocalDateTime.of(gun.tarih, LocalTime.parse(gun.saatler[i])).isBefore(simdi)
                val siradaki = bu && i == sonrakiIdx
                val oruc = bu && ramazan && (i == 0 || i == 4)
                val vurgulu = siradaki || oruc
                val renkI = if (vurgulu) renk(0xFF1B5E20, 0xFF66BB6A) else renk(0xFF222222, 0xFFE6ECE6)
                val sol = metin(Api.VAKIT_ADLARI[i], 16f, renkI, vurgulu)
                val sag = metin(gun.saatler[i], 16f, renkI, vurgulu)
                if (gecmis) {
                    sol.alpha = 0.45f
                    sag.alpha = 0.45f
                }
                satir.addView(sol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                satir.addView(sag)
                kutu.addView(satir)
            }
            kartlar.add(kutu)
        }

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

    private fun geriSayim(d: Duration): String {
        val s = maxOf(0L, d.seconds)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sn = s % 60
        return when {
            h > 0 -> "$h sa $m dk"
            m > 0 -> "$m dk $sn sn"
            else -> "$sn sn"
        }
    }

    // Her saniye: geri sayım. Dakika ve gün değişince liste ve veri yenilenir.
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

        val satir = g.firstOrNull { it.tarih == LocalDate.now() }
        if (satir == null) {
            sonrakiTv.text = "Bugünün vakti listede yok, yenileyin."
            return
        }
        val i = sonrakiIndeks(satir, simdi)
        sonrakiTv.text = if (i < 0) {
            "Bugünün vakitleri geçti."
        } else {
            val t = LocalDateTime.of(satir.tarih, LocalTime.parse(satir.saatler[i]))
            val kalan = geriSayim(Duration.between(simdi, t))
            when {
                ramazanAktif() && i == 0 -> "Sahura $kalan kaldı"
                ramazanAktif() && i == 4 -> "İftara $kalan kaldı"
                else -> "${Api.VAKIT_ADLARI[i]} vaktine $kalan kaldı"
            }
        }

        val dk = "${simdi.hour}:${simdi.minute}"
        if (dk != sonDakika) {
            sonDakika = dk
            ciz()
        }
    }

    private fun konumSecDialog() {
        if (konumlar.isEmpty()) {
            konumEkleDialog()
            return
        }
        val adlar = konumlar.map { it.ad }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Kayıtlı konumlar")
            .setItems(adlar) { _, i ->
                aktifKonumSec(konumlar[i].ilceId)
                yukleAktif(false)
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

    private fun temaAd(t: String): String = when (t) {
        "acik" -> "Açık"
        "koyu" -> "Koyu"
        else -> "Sistem"
    }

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
            setBackgroundColor(renk(0xFFFFFFFF, 0xFF1E241F))
        }
        kutu.addView(metin("Ayarlar", 20f, renk(0xFF1B5E20, 0xFF66BB6A), true))

        val temaSira = listOf("sistem", "acik", "koyu")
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
            setTextColor(renk(0xFF222222, 0xFFE6ECE6))
            setChecked(Ayar.titresim(this@MainActivity))
            setOnCheckedChangeListener { _, c -> Ayar.titresimYaz(this@MainActivity, c) }
        }
        val kaliciCb = CheckBox(this).apply {
            text = "Kalıcı geri sayım bildirimi"
            setTextColor(renk(0xFF222222, 0xFFE6ECE6))
            setChecked(Ayar.kalici(this@MainActivity))
            setOnCheckedChangeListener { _, c ->
                Ayar.kaliciYaz(this@MainActivity, c)
                Bildirim.kaliciGuncelle(this@MainActivity)
            }
        }
        val sadeCb = CheckBox(this).apply {
            text = "Sade görünüm"
            setTextColor(renk(0xFF222222, 0xFFE6ECE6))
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
