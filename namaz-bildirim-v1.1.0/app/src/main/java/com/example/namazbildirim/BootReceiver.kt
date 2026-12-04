package com.example.namazbildirim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Telefon yeniden başlatılınca alarmları yeniden kurar
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val bekle = goAsync()
        Thread {
            try {
                Bildirim.kanallariKur(ctx)
                Zamanlayici.aktifiPlanla(ctx, zorla = false)
            } catch (e: Exception) {
                // Bir sonraki açılışta uygulama alarmları yeniden kurar
            } finally {
                bekle.finish()
            }
        }.start()
    }
}
