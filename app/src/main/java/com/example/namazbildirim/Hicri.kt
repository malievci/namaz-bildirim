package com.example.namazbildirim

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

// Hicri tarih Umm al-Qura takvimine göredir. Diyanet'in ilanıyla bir gün fark edebilir.
object Hicri {
    private val AYLAR = listOf(
        "Muharrem", "Safer", "Rebiülevvel", "Rebiülahir", "Cemaziyelevvel", "Cemaziyelahir",
        "Recep", "Şaban", "Ramazan", "Şevval", "Zilkade", "Zilhicce"
    )

    // "ay-gün" anahtarıyla dini gün ve kandiller (gece kandilleri, gündüz tarihine göre yazılır)
    private val OZEL = mapOf(
        "1-10" to "Aşure Günü",
        "3-12" to "Mevlid Kandili",
        "7-27" to "Miraç Kandili",
        "8-15" to "Berat Kandili",
        "9-1" to "Ramazan'ın başlangıcı",
        "9-27" to "Kadir Gecesi",
        "9-29" to "Ramazan Bayramı arifesi",
        "10-1" to "Ramazan Bayramı 1. gün",
        "10-2" to "Ramazan Bayramı 2. gün",
        "10-3" to "Ramazan Bayramı 3. gün",
        "12-9" to "Kurban Bayramı arifesi",
        "12-10" to "Kurban Bayramı 1. gün",
        "12-11" to "Kurban Bayramı 2. gün",
        "12-12" to "Kurban Bayramı 3. gün",
        "12-13" to "Kurban Bayramı 4. gün"
    )

    private fun bugunHicri(): HijrahDate = HijrahDate.from(LocalDate.now())

    // Örn: ("15 Şaban 1448", "Berat Kandili")
    fun bugun(): Pair<String, String?> {
        val h = bugunHicri()
        val gun = h.get(ChronoField.DAY_OF_MONTH)
        val ay = h.get(ChronoField.MONTH_OF_YEAR)
        val yil = h.get(ChronoField.YEAR)
        return Pair("$gun ${AYLAR[ay - 1]} $yil", OZEL["$ay-$gun"])
    }

    fun ramazanMi(): Boolean = bugunHicri().get(ChronoField.MONTH_OF_YEAR) == 9
}
