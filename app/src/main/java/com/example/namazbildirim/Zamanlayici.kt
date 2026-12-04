package com.example.namazbildirim

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class Sonraki(val ad: String, val zaman: Long)

// Vakit alarmları kurar. Uygulama kapalıyken de çalışır.
object Zamanlayici {
    const val ACTION_ALARM = "com.example.namazbildirim.ALARM"
    const val ACTION_GUNLUK = "com.example.namazbildirim.GUNLUK"
    const val EXTRA_TIP = "tip"
    const val EXTRA_AD = "ad"
    const val EXTRA_ZAMAN = "zaman"
    private const val GUNLUK_KOD = 9999

    private fun am(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun kod(gun: Int, vakit: Int, tip: Int) = gun * 100 + vakit * 2 + tip

    private fun intent(ctx: Context, action: String) =
        Intent(ctx, AlarmReceiver::class.java).setAction(action)

    fun iptalEt(ctx: Context) {
        val a = am(ctx)
        for (g in 0..7) for (v in 0..5) for (t in 0..1) {
            val pi = PendingIntent.getBroadcast(
                ctx, kod(g, v, t), intent(ctx, ACTION_ALARM),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                a.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun kur(ctx: Context, requestCode: Int, zaman: Long, tip: String, ad: String, vakitZaman: Long) {
        val i = intent(ctx, ACTION_ALARM)
            .putExtra(EXTRA_TIP, tip)
            .putExtra(EXTRA_AD, ad)
            .putExtra(EXTRA_ZAMAN, vakitZaman)
        val pi = PendingIntent.getBroadcast(
            ctx, requestCode, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val a = am(ctx)
        if (Build.VERSION.SDK_INT >= 31 && !a.canScheduleExactAlarms()) {
            a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        } else {
            a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, zaman, pi)
        }
    }

    fun planla(ctx: Context, konum: Konum, gunler: List<Gun>) {
        iptalEt(ctx)
        val simdi = System.currentTimeMillis()
        val bugun = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val onceDk = Ayar.onceDk(ctx)

        for (gun in gunler) {
            val idx = ChronoUnit.DAYS.between(bugun, gun.tarih).toInt()
            if (idx !in 0..7) continue
            for (v in 0..5) {
                if (v == 1) continue // Güneş namaz vakti değil
                val t = LocalDateTime.of(gun.tarih, LocalTime.parse(gun.saatler[v]))
                    .atZone(zone).toInstant().toEpochMilli()
                if (onceDk > 0) {
                    val u = t - onceDk * 60_000L
                    if (u > simdi) kur(ctx, kod(idx, v, 0), u, "uyari", Api.VAKIT_ADLARI[v], t)
                }
                if (t > simdi) kur(ctx, kod(idx, v, 1), t, "vakit", Api.VAKIT_ADLARI[v], t)
            }
        }
        gunlukKur(ctx)
        Bildirim.kaliciGuncelle(ctx)
        WidgetGuncelle.guncelle(ctx)
    }

    // Her gece 00:10'da alarmları yeniler (gerekirse veriyi de indirir)
    private fun gunlukKur(ctx: Context) {
        val yarin = LocalDate.now().plusDays(1).atTime(0, 10)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(
            ctx, GUNLUK_KOD, intent(ctx, ACTION_GUNLUK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am(ctx).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, yarin, pi)
    }

    // Aktif konumun alarmlarını önbellekten (gerekirse internetten) kurar
    fun aktifiPlanla(ctx: Context, zorla: Boolean) {
        val id = Ayar.aktifId(ctx) ?: return
        val konum = Ayar.konumlar(ctx).firstOrNull { it.ilceId == id } ?: return
        val gunler = Api.getir(ctx, id, zorla, konum.ad).first
        planla(ctx, konum, gunler)
    }

    // Aktif konumda şu andan sonraki ilk vakit (Güneş hariç)
    fun sonrakiVakit(ctx: Context): Sonraki? {
        val id = Ayar.aktifId(ctx) ?: return null
        val g = Api.onbellekOku(ctx, id) ?: return null
        val simdi = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        for (gun in g.sortedBy { it.tarih }) {
            for (v in 0..5) {
                if (v == 1) continue
                val t = LocalDateTime.of(gun.tarih, LocalTime.parse(gun.saatler[v]))
                    .atZone(zone).toInstant().toEpochMilli()
                if (t > simdi) return Sonraki(Api.VAKIT_ADLARI[v], t)
            }
        }
        return null
    }
}
