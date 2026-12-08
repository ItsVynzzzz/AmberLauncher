package com.israadev.nuxlauncher.core.seasonal

/*
 * Musim Natal: hiasan Natal (pohon, rangkaian lampu) hanya tampil di musimnya, 1 Desember sampai 6 Januari.
 * Tanpa kelas Android supaya aturannya bisa diuji sebagai Kotlin biasa.
 */
object ChristmasSeason {
    const val LAST_JANUARY_DAY = 6

    /** [month] 1..12 dan [day] 1..31 (tanggal hari ini). */
    fun isActive(month: Int, day: Int): Boolean =
        month == 12 || (month == 1 && day in 1..LAST_JANUARY_DAY)

    /** Tahun musim Natal: Januari masih termasuk musim yang dimulai Desember tahun sebelumnya. */
    fun seasonYear(year: Int, month: Int): Int = if (month == 1) year - 1 else year
}
