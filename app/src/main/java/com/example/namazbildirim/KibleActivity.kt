package com.example.namazbildirim

import android.graphics.drawable.GradientDrawable
import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.GradientDrawable
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Kâbe'nin koordinatları
private const val KABE_LAT = 21.4225
private const val KABE_LON = 39.8262
private const val REQ_IZIN = 3
private const val REQ_GPS_AYAR = 4

class KibleActivity : Activity(), SensorEventListener {

    private lateinit var sm: SensorManager
    private var sensor: Sensor? = null
    private lateinit var pusula: PusulaView
    private lateinit var durumTv: TextView
    private lateinit var kibleTv: TextView
    private lateinit var uyariTv: TextView
    private var kibleDerece: Float? = null
    private var sonHeading = 0f
    private var sonUyari = ""
    private val rotMat = FloatArray(9)
    private val orient = FloatArray(3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFF76A88C.toInt(), 0xFF4D7D64.toInt())
            )
            setPadding(dp(20), dp(12), dp(20), dp(20))
        }

        // Başlık satırı
        val ust = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ust.addView(TextView(this).apply {
            text = "Kıble"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTypeface(null, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        ust.addView(Button(this).apply {
            text = "‹ Geri"
            setAllCaps(false)
            setBackgroundColor(0)
            setTextColor(Color.WHITE)
            setOnClickListener { onBackPressed() }
        })
        kok.addView(ust)

        uyariTv = TextView(this).apply {
            setTextColor(0xFFFFF59D.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(4))
        }
        kok.addView(uyariTv)

        // Pusula alanı: kalan boşluğu kaplar
        pusula = PusulaView(this)
        kok.addView(pusula, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        // Alt bilgi kartı
        val kart = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(0x26FFFFFF)
                setCornerRadius(dp(18).toFloat())
            }
        }
        kibleTv = TextView(this).apply {
            text = "Kıble açısı hesaplanıyor..."
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
        }
        durumTv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        kart.addView(kibleTv)
        kart.addView(durumTv)
        kok.addView(kart, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, dp(12), 0, 0) })

        setContentView(kok)

        if (sensor == null) uyari("Bu cihazda pusula sensörü bulunamadı.")

        // İzin varsa son bilinen konumla kıbleyi hemen göster, sonra taze konumu al
        ilkKonumuDene()
        konumIzniIste()
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        sensor?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onPause() {
        super.onPause()
        sm.unregisterListener(this)
    }

    private fun uyari(metin: String) {
        sonUyari = metin
        uyariTv.text = metin
    }

    private fun konumIzniVar(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun gpsAcikMi(): Boolean {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    // Anında gösterim için en yeni son bilinen konum (yaşı ne olursa olsun)
    private fun ilkKonumuDene() {
        if (!konumIzniVar()) return
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val son: Location? = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull {
                try {
                    lm.getLastKnownLocation(it)
                } catch (e: SecurityException) {
                    null
                }
            }
            .maxByOrNull { it.time }
        if (son != null) kibleAyarla(son.latitude, son.longitude)
    }

    private fun kibleAyarla(lat: Double, lon: Double) {
        val k = kibleAcisi(lat, lon).toFloat()
        kibleDerece = k
        kibleTv.text = "Kıble açısı: %.0f°".format(k)
        pusula.guncelle(sonHeading, k)
    }

    // Sıra: izin → GPS açık mı → taze konum → kıble açısı
    private fun konumIzniIste() {
        if (!konumIzniVar()) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                REQ_IZIN
            )
            return
        }
        gpsKontrolEt()
    }

    private fun gpsKontrolEt() {
        if (!gpsAcikMi()) {
            uyari("GPS kapalı. Kıble için konumu açın.")
            startActivityForResult(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), REQ_GPS_AYAR)
            return
        }
        konumAlVeHesapla()
    }

    private fun konumAlVeHesapla() {
        uyari("")
        Konumcu.konumAl(this) { loc: Location? ->
            if (loc == null) {
                if (kibleDerece == null) {
                    uyari("Konum alınamadı. GPS'in açık olduğundan emin olup tekrar deneyin.")
                }
            } else {
                kibleAyarla(loc.latitude, loc.longitude)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_IZIN) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                ilkKonumuDene()
                gpsKontrolEt()
            } else {
                uyari("Kıble için konum izni gerekli. İzin verilmeden kıble hesaplanamaz.")
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_GPS_AYAR) {
            if (gpsAcikMi()) {
                konumAlVeHesapla()
            } else {
                uyari("GPS hâlâ kapalı. Kıble için konumu açmanız gerekiyor.")
            }
        }
    }

    // Konum yoksa geri tuşu sessizce çıkarmaz, aynı uyarıyı gösterir
    override fun onBackPressed() {
        if (kibleDerece != null) {
            super.onBackPressed()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Kıble")
            .setMessage(if (sonUyari.isEmpty()) "Kıble için konum gerekli." else sonUyari)
            .setPositiveButton("Tekrar dene") { _, _ -> konumIzniIste() }
            .setNegativeButton("Çık") { _, _ -> finish() }
            .show()
    }

    // Verilen koordinattan Kâbe'ye büyük daire yönü (kuzeyden saat yönünde, derece)
    private fun kibleAcisi(lat: Double, lon: Double): Double {
        val kLat = Math.toRadians(KABE_LAT)
        val pLat = Math.toRadians(lat)
        val dLon = Math.toRadians(KABE_LON - lon)
        val y = sin(dLon) * cos(kLat)
        val x = cos(pLat) * sin(kLat) - sin(pLat) * cos(kLat) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rotMat, event.values)
        SensorManager.getOrientation(rotMat, orient)
        val heading = ((Math.toDegrees(orient[0].toDouble()) + 360.0) % 360.0).toFloat()
        sonHeading = heading
        pusula.guncelle(heading, kibleDerece)

        val k = kibleDerece ?: return
        // Pozitif fark: kıble telefonun sağında
        val fark = ((k - heading + 540f) % 360f) - 180f
        durumTv.text = when {
            abs(fark) < 5f -> "Kıble yönündesiniz"
            fark > 0 -> "${"%.0f".format(abs(fark))}° sağa çevirin"
            else -> "${"%.0f".format(abs(fark))}° sola çevirin"
        }
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
        val dusuk = accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
            accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE
        if (dusuk) {
            uyari("Pusula kalibre değil. Telefonu havada 8 çizer gibi sallayın.")
        } else if (sonUyari.startsWith("Pusula kalibre")) {
            uyari("")
        }
    }
}

// Pusula çizimi. Dış halka cihaza göre döner, Kâbe kıble yönünde durur, üstte sabit işaret.
class PusulaView(ctx: Context) : View(ctx) {
    private var heading = 0f
    private var kible: Float? = null

    private val altin = 0xFFF2D27A.toInt()

    private val diskDolgu = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x1FFFFFFF
    }
    private val cerceve = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0x80FFFFFF.toInt()
    }
    private val tikKisa = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2f
        color = 0x66FFFFFF
    }
    private val tikUzun = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 4f
        color = Color.WHITE
    }
    private val harf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 34f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val kuzeyHarf = Paint(harf).apply { color = altin }
    private val kiblePerde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = altin
        pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
    }
    private val rozet = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xF2FFFFFF.toInt()
        setShadowLayer(12f, 0f, 4f, 0x55000000)
    }
    private val kabeGovde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF111111.toInt()
    }
    private val kabeKusak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = altin
    }
    private val kabeKenar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = altin
    }
    private val isaretci = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
        setShadowLayer(8f, 0f, 2f, 0x66000000)
    }
    private val merkez = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = altin
    }

    fun guncelle(h: Float, k: Float?) {
        heading = h
        kible = k
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx, cy) * 0.74f

        // Dial zemini ve çerçeve (cihazla dönmez, sabit)
        c.drawCircle(cx, cy, r, diskDolgu)

        // Dönen kısım: cihaz döndükçe ters yönde döner
        c.save()
        c.rotate(-heading, cx, cy)
        c.drawCircle(cx, cy, r, cerceve)

        // Derece çizgileri: her 5° kısa, 45° uzun
        for (d in 0 until 360 step 5) {
            val a = Math.toRadians(d.toDouble())
            val uzun = d % 45 == 0
            val dis = r - (if (uzun) 22f else 12f)
            val p = if (uzun) tikUzun else tikKisa
            c.drawLine(
                cx + dis * sin(a).toFloat(), cy - dis * cos(a).toFloat(),
                cx + r * sin(a).toFloat(), cy - r * cos(a).toFloat(), p
            )
        }

        // Yön harfleri
        val harfUzaklik = r - 58f
        for ((derece, ad) in listOf(0 to "K", 90 to "D", 180 to "G", 270 to "B")) {
            val a = Math.toRadians(derece.toDouble())
            val x = cx + harfUzaklik * sin(a).toFloat()
            val y = cy - harfUzaklik * cos(a).toFloat() + 12f
            c.drawText(ad, x, y, if (derece == 0) kuzeyHarf else harf)
        }

        // Kıble çizgisi ve Kâbe rozeti
        kible?.let { k ->
            val a = Math.toRadians(k.toDouble())
            val kx = cx + (r - 6f) * sin(a).toFloat()
            val ky = cy - (r - 6f) * cos(a).toFloat()
            val ix = cx + 48f * sin(a).toFloat()
            val iy = cy - 48f * cos(a).toFloat()
            c.drawLine(ix, iy, kx, ky, kiblePerde)
            kabeRozeti(c, kx, ky)
        }
        c.restore()

        // Sabit üst işaret ve merkez
        val ok = Path().apply {
            moveTo(cx, cy - r - 30f)
            lineTo(cx - 16f, cy - r - 4f)
            lineTo(cx + 16f, cy - r - 4f)
            close()
        }
        c.drawPath(ok, isaretci)
        c.drawCircle(cx, cy, 10f, merkez)
        c.drawCircle(cx, cy, 4f, diskDolgu.apply { color = 0xFF2F5A45.toInt() })
    }

    // Beyaz rozet üstünde, altın kenarlı siyah Kâbe. Net görünmesi için kendi zemini var.
    private fun kabeRozeti(c: Canvas, x: Float, y: Float) {
        c.drawCircle(x, y, 34f, rozet)
        val s = 26f
        val govde = RectF(x - s / 2, y - s / 2, x + s / 2, y + s / 2)
        c.drawRoundRect(govde, 3f, 3f, kabeGovde)
        // Altın kuşak
        c.drawRect(x - s / 2, y - s / 2 + s * 0.28f, x + s / 2, y - s / 2 + s * 0.40f, kabeKusak)
        // Kapı
        c.drawRect(x + s * 0.12f, y + s * 0.10f, x + s * 0.30f, y + s / 2, kabeKusak)
        c.drawRoundRect(govde, 3f, 3f, kabeKenar)
    }

    private fun sin(a: Double): Double = kotlin.math.sin(a)
    private fun cos(a: Double): Double = kotlin.math.cos(a)
}