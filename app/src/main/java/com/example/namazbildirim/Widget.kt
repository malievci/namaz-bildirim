package com.example.namazbildirim

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object WidgetGuncelle {
    fun guncelle(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, VakitWidget::class.java))
        if (ids.isNotEmpty()) VakitWidget.guncelleIds(ctx, mgr, ids)
    }
}

class VakitWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        guncelleIds(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private val SAAT = DateTimeFormatter.ofPattern("HH:mm")

        fun guncelleIds(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
            val s = Zamanlayici.sonrakiVakit(ctx)
            val acilis = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            for (id in ids) {
                val rv = RemoteViews(ctx.packageName, R.layout.widget_vakit)
                if (s == null) {
                    rv.setTextViewText(R.id.w_ad, "Konum seçilmedi")
                    rv.setChronometer(R.id.w_geri, SystemClock.elapsedRealtime(), null, false)
                    rv.setTextViewText(R.id.w_saat, "Uygulamayı açıp konum ekleyin")
                } else {
                    val kalan = s.zaman - System.currentTimeMillis()
                    rv.setTextViewText(R.id.w_ad, "Sıradaki: ${s.ad}")
                    rv.setChronometerCountDown(R.id.w_geri, true)
                    rv.setChronometer(R.id.w_geri, SystemClock.elapsedRealtime() + kalan, null, true)
                    val saat = Instant.ofEpochMilli(s.zaman).atZone(ZoneId.systemDefault()).toLocalTime().format(SAAT)
                    rv.setTextViewText(R.id.w_saat, saat)
                }
                rv.setOnClickPendingIntent(R.id.w_kok, acilis)
                mgr.updateAppWidget(id, rv)
            }
        }
    }
}
