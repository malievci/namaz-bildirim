package com.example.namazbildirim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Bildirim {
    private const val ID_UYARI = 1
    private const val ID_VAKIT = 2
    private const val ID_KALICI = 3
    private const val KANAL_KALICI = "kalici"

    private fun kanal(titresim: Boolean, uyari: Boolean): String = when {
        uyari && titresim -> "uyari_titresim"
        uyari -> "uyari_sessiz"
        titresim -> "vakit_titresim"
        else -> "vakit_sessiz"
    }

    fun kanallariKur(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val liste = mutableListOf<NotificationChannel>()
        for (titresim in listOf(true, false)) {
            liste.add(NotificationChannel(kanal(titresim, true), "Vakit uyarısı", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Vakte belirlenen süre kala gösterilen geri sayım"
                setSound(null, null)
                enableVibration(titresim)
                if (titresim) vibrationPattern = longArrayOf(0, 300, 200, 300)
            })
            liste.add(NotificationChannel(kanal(titresim, false), "Vakit girdi", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Vakit girdiğinde gösterilen bildirim"
                setSound(null, null)
                enableVibration(titresim)
                if (titresim) vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 500)
            })
        }
        liste.add(NotificationChannel(KANAL_KALICI, "Kalıcı geri sayım", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Sıradaki vakte kalan süreyi sürekli gösterir"
            setSound(null, null)
            enableVibration(false)
        })
        nm.createNotificationChannels(liste)
    }

    private fun acilis(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    // Vaktin belirlenen süre kadar önce gösterdiği bildirim. Kullanıcı kaydırıp kapatana kadar kalır.
    fun uyari(ctx: Context, ad: String, vakitZaman: Long) {
        val n = Notification.Builder(ctx, kanal(Ayar.titresim(ctx), true))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("$ad vaktine kalan süre")
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(vakitZaman)
            .setShowWhen(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(acilis(ctx))
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(ID_UYARI, n)
    }

    fun vakitGirdi(ctx: Context, ad: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.cancel(ID_UYARI)
        val n = Notification.Builder(ctx, kanal(Ayar.titresim(ctx), false))
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("$ad vakti girdi")
            .setContentText("Namaz vakti girdi")
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(acilis(ctx))
            .build()
        nm.notify(ID_VAKIT, n)
        kaliciGuncelle(ctx)
    }

    // Kalıcı geri sayım: sıradaki vakte kalan süre, kapatılamaz bildirim olarak görünür.
    // Vakit girince veya gece yenilenince güncellenir.
    fun kaliciGuncelle(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val s = if (Ayar.kalici(ctx)) Zamanlayici.sonrakiVakit(ctx) else null
        if (s == null) {
            nm.cancel(ID_KALICI)
            return
        }
        kanallariKur(ctx)
        val n = Notification.Builder(ctx, KANAL_KALICI)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Sıradaki vakit: ${s.ad}")
            .setContentText("Kalan süre")
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(s.zaman)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(acilis(ctx))
            .build()
        nm.notify(ID_KALICI, n)
    }

    fun testUyari(ctx: Context) {
        kanallariKur(ctx)
        uyari(ctx, "Test", System.currentTimeMillis() + 10 * 60_000L)
    }

    fun testVakit(ctx: Context) {
        kanallariKur(ctx)
        vakitGirdi(ctx, "Test")
    }
}
