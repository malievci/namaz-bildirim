package com.example.namazbildirim

import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import java.util.Locale

// ilId / ilceId null ise o seviye eşleşmedi (kullanıcı listeden seçecek)
data class Eslesme(val ilId: String?, val ilAd: String, val ilceId: String?, val ilceAd: String?)

object Konumcu {

    // Türkçe büyük/küçük harf sorunlarını önlemek için I, İ, ı hepsini i'ye çevirir
    fun norm(s: String): String =
        s.replace('I', 'i').replace('İ', 'i').replace('ı', 'i').lowercase(Locale.ROOT).trim()

    private fun eslesiyor(a: String, b: String): Boolean {
        val x = norm(a)
        val y = norm(b)
        if (x.isEmpty() || y.isEmpty()) return false
        return x == y || x.contains(y) || y.contains(x)
    }

    // GPS'ten ilk konumu alır. Yakın zamanda alınmış son konum varsa onu kullanır.
    fun konumAl(ctx: Context, geri: (Location?) -> Unit) {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val saglayici = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .firstOrNull { lm.isProviderEnabled(it) }
        if (saglayici == null) {
            geri(null)
            return
        }

        val son = try {
            lm.getLastKnownLocation(saglayici)
        } catch (e: SecurityException) {
            null
        }
        if (son != null && System.currentTimeMillis() - son.time < 10 * 60_000L) {
            geri(son)
            return
        }

        var bitti = false
        val holder = arrayOfNulls<LocationListener>(1)

        fun bitir(loc: Location?) {
            if (bitti) return
            bitti = true
            holder[0]?.let { lm.removeUpdates(it) }
            geri(loc)
        }

        val dinleyici = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                bitir(loc)
            }
        }
        holder[0] = dinleyici

        try {
            lm.requestLocationUpdates(saglayici, 0L, 0f, dinleyici, Looper.getMainLooper())
        } catch (e: SecurityException) {
            geri(null)
            return
        }

        // 20 saniyede konum gelmezse son bilinen konumu kullan
        Handler(Looper.getMainLooper()).postDelayed({
            val s = try {
                lm.getLastKnownLocation(saglayici)
            } catch (e: SecurityException) {
                null
            }
            bitir(s)
        }, 20_000L)
    }

    // Koordinattan il/ilçe adı bulur ve Diyanet listesiyle eşleştirir. Ağ gerektirir.
    fun bul(ctx: Context, lat: Double, lon: Double): Eslesme? {
        val adres = try {
            Geocoder(ctx, Locale("tr")).getFromLocation(lat, lon, 1)?.firstOrNull()
        } catch (e: Exception) {
            null
        } ?: return null

        val il = adres.adminArea ?: return null
        val ilce = adres.subAdminArea ?: adres.locality

        val ilEsle = Api.sehirler().firstOrNull { eslesiyor(it.second, il) }
            ?: return Eslesme(null, il, null, null)

        val ilceEsle = if (ilce == null) {
            null
        } else {
            Api.ilceler(ilEsle.first).firstOrNull { eslesiyor(it.second, ilce) }
        }

        return Eslesme(ilEsle.first, ilEsle.second, ilceEsle?.first, ilceEsle?.second)
    }
}
