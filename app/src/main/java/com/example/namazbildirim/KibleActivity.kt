package com.example.namazbildirim

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Bundle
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

class KibleActivity : Activity(), SensorEventListener {

    private lateinit var sm: SensorManager
    private var sensor: Sensor? = null
    private lateinit var pusula: PusulaView
    private lateinit var bilgiTv: TextView
    private lateinit var uyariTv: TextView
    private var kibleDerece: Float? = null
    private val rotMat = FloatArray(9)
    private val orient = FloatArray(3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)

        val kok = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0E0E0F.toInt())
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }

        // Üst satır: başlık ve geri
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
            setTextColor(0xFFFF5A36.toInt())
            setOnClickListener { finish() }
        })
        kok.addView(ust)

        // Uyarılar: kalibrasyon, sensör yok, izin ve konum durumu
        uyariTv = TextView(this).apply {
            setTextColor(0xFFFFB74D.toInt())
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
            uyariTv.text = "Bu cihazda pusula sensörü bulunamadı."
        }
        konumAlVeHesapla()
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

    private fun konumIzniVar(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun konumAlVeHesapla() {
        if (!konumIzniVar()) {
            bilgiTv.text = "Kıble için konum izni gerekli."
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                3
            )
            return
        }
        bilgiTv.text = "Konum alınıyor..."
        Konumcu.konumAl(this) { loc: Location? ->
            if (loc == null) {
                bilgiTv.text = "Konum alınamadı. GPS'i açıp tekrar deneyin."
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
        if (requestCode == 3) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) konumAlVeHesapla()
            else bilgiTv.text = "Konum izni verilmedi."
        }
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
        // Kıble farkı: pozitif ise kıble telefonun sağında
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
        } else if (sensor != null) {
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
        color = 0xFF3A3A3C.toInt()
    }
    private val harf = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 40f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val kuzeyHarf = Paint(harf).apply { color = 0xFFFF5A36.toInt() }
    private val cizgi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 4f
        color = 0xFFFF5A36.toInt()
    }
    private val kabeGovde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF141414.toInt()
    }
    private val kabeKusak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFD4AF37.toInt()
    }
    private val isaretci = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFF5A36.toInt()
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
        val ok = android.graphics.Path().apply {
            moveTo(cx, cy - r - 36f)
            lineTo(cx - 18f, cy - r - 8f)
            lineTo(cx + 18f, cy - r - 8f)
            close()
        }
        c.drawPath(ok, isaretci)

        // Dış halka: cihaz döndükçe ters yönde döner, böylece K gerçek kuzeyi gösterir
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

        // Merkez nokta
        c.drawCircle(cx, cy, 8f, isaretci)
    }

    // Basit Kâbe ikonu: siyah küp ve altın kuşak
    private fun kabeCiz(c: Canvas, x: Float, y: Float, b: Float) {
        c.drawRect(x - b / 2, y - b / 2, x + b / 2, y + b / 2, kabeGovde)
        c.drawRect(x - b / 2, y - b / 6, x + b / 2, y + b / 12, kabeKusak)
    }

    private fun sin(a: Double): Double = kotlin.math.sin(a)
    private fun cos(a: Double): Double = kotlin.math.cos(a)
}
