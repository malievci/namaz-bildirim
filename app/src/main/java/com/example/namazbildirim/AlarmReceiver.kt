package com.example.namazbildirim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val bekle = goAsync()
        Thread {
            try {
                Bildirim.kanallariKur(ctx)
                when (intent.action) {
                    Zamanlayici.ACTION_ALARM -> {
                        val ad = intent.getStringExtra(Zamanlayici.EXTRA_AD) ?: ""
                        if (intent.getStringExtra(Zamanlayici.EXTRA_TIP) == "uyari") {
                            Bildirim.uyari(ctx, ad, intent.getLongExtra(Zamanlayici.EXTRA_ZAMAN, 0L))
                        } else {
                            Bildirim.vakitGirdi(ctx, ad)
                        }
                        WidgetGuncelle.guncelle(ctx)
                    }
                    Zamanlayici.ACTION_GUNLUK -> Zamanlayici.aktifiPlanla(ctx, zorla = false)
                }
            } catch (e: Exception) {
                // Bir sonraki tetiklemede yeniden denenir
            } finally {
                bekle.finish()
            }
        }.start()
    }
}
