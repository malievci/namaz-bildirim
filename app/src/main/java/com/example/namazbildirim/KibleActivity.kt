package com.example.namazbildirim

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
    private lateinit var bilgiTv: TextView
    private lateinit var uyariTv: TextView
    private var kibleDerece: Float? = null
    private var sonUyari = ""
    private val rotMat = FloatArray(9)
    private val orient = FloatArray(3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

        // Yumuşak yeşil arka plan. Kâbe siyah olduğu için zemin koyu değil.
        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF5C8D74.toInt())
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }

        val ust = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        ust.addView(TextView(this).apply {
            text = "Kıble"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setTypeface(null, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        ust.addView(Button(this).apply {
            text = "Geri"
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
            setPadding(0, dp(8), 0, dp(8))
        }
        kok.addView(uyariTv)

        pusula = PusulaView(this)
        kok.addView(pusula, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        bilgiTv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
        }
        kok.addView(bilgiTv)

        setContentView(kok)

        if (sensor == null) {
            uyari("Bu cihazda pusula sensörü bulunamadı.")
        }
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

    // Sıra: izin → GPS açık mı → konum → kıble açısı
    private fun konumIzniIste() {
        if (!konumIzniVar()) {
            bilgiTv.text = ""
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
            // Doğrudan konum ayarlarını aç. Kullanıcı dönünce tekrar kontrol edilir.
            uyari("GPS kapalı. Kıble için konumu açın.")
            startActivityForResult(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), REQ_GPS_AYAR)
            return
        }
        konumAlVeHesapla()
    }

    private fun konumAlVeHesapla() {
        uyari("")
        bilgiTv.text = "Konum alınıyor..."
        Konumcu.konumAl(this) { loc: Location? ->
            if (loc == null) {
                bilgiTv.text = ""
                uyari("Konum alınamadı. GPS'in açık olduğundan emin olup tekrar deneyin.")
            } else {
                kibleDerece = kibleAcisi(loc.latitude, loc.longitude).toFloat()
                bilgiTv.text = "Kıble açısı: %.0f°".format(kibleDerece)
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
        pusula.guncelle(heading, kibleDerece)

        val k = kibleDerece ?: return
        // Pozitif fark: kıble telefonun sağında
        val fark = ((k - heading + 540f) % 360f) - 180f
        bilgiTv.text = when {
            abs(fark) < 5f -> "Kıble yönündesiniz"
            fark > 0 -> "Kıble ${"%.0f".format(abs(fark))}° sağda"
            else -> "Kıble ${"%.0f".format(abs(fark))}° solda"
        }
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {
        val dusuk = accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW ||
            accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE
        if (dusuk) {
            uyariTv.text = "Pusula kalibre değil. Telefonu havada 8 çizer gibi sallayın."
        } else if (uyariTv.text.toString().startsWith("Pusula kalibre")) {
            uyariTv.text = ""
        }
    }
}

// Pusula çizimi: dış halka cihaza göre döner, Kâbe ikonu kıble yönünde durur, üstte sabit işaret
class PusulaView(ctx: Context) : View(ctx) {
    private var heading = 0f
    private var kible: Float? = null

    private val halka = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = 0x80FFFFFF.toInt()
    }
    private val harf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 40f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val kuzeyHarf = Paint(harf).apply { color = 0xFFFFF59D.toInt() }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 4f
        color = 0xCCFFFFFF.toInt()
    }
    private val kabeGovde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF000000.toInt()
    }
    private val kabeKusak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFD4AF37.toInt()
    }
    private val isaretci = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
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
        val r = min(cx, cy) * 0.78f

        // Üst sabit işaret (telefonun üst yönü)
        val ok = Path().apply {
            moveTo(cx, cy - r - 36f)
            lineTo(cx - 18f, cy - r - 8f)
            lineTo(cx + 18f, cy - r - 8f)
            close()
        }
        c.drawPath(ok, isaretci)

        // Dış halka: cihaz döndükçe ters yönde döner, K gerçek kuzeyi gösterir
        c.save()
        c.rotate(-heading, cx, cy)
        c.drawCircle(cx, cy, r, halka)

        val harfUzaklik = r - 56f
        for ((derece, ad) in listOf(0 to "K", 90 to "D", 180 to "G", 270 to "B")) {
            val a = Math.toRadians(derece.toDouble())
            val x = cx + harfUzaklik * sin(a).toFloat()
            val y = cy - harfUzaklik * cos(a).toFloat() + 14f
            c.drawText(ad, x, y, if (derece == 0) kuzeyHarf else harf)
        }

        kible?.let { k ->
            val a = Math.toRadians(k.toDouble())
            val kx = cx + r * sin(a).toFloat()
            val ky = cy - r * cos(a).toFloat()
            c.drawLine(cx, cy, kx, ky, cizgi)
            kabeCiz(c, kx, ky, 50f)
        }
        c.restore()

        c.drawCircle(cx, cy, 8f, isaretci)
    }

    // Kâbe ikonu: siyah küp ve altın kuşak
    private fun kabeCiz(c: Canvas, x: Float, y: Float, b: Float) {
        c.drawRect(x - b / 2, y - b / 2, x + b / 2, y + b / 2, kabeGovde)
        c.drawRect(x - b / 2, y - b / 6, x + b / 2, y + b / 12, kabeKusak)
    }

    private fun sin(a: Double): Double = kotlin.math.sin(a)
    private fun cos(a: Double): Double = kotlin.math.cos(a)
}