package bo.nuvora.app.core.common

import java.util.Calendar
import java.util.Locale

/**
 * Pure-Kotlin calendar date safe across Android API 24+ and JVM tests without requiring
 * core library desugaring.
 */
data class NuvoraDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<NuvoraDate> {

    init {
        require(isValidDate(year, month, day)) { "Fecha inválida: $year-$month-$day" }
    }

    fun toIsoString(): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

    fun toDisplayString(): String =
        String.format(Locale.US, "%02d/%02d/%04d", day, month, year)

    override fun compareTo(other: NuvoraDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    /**
     * Calculates completed full years of service from [this] hire date up to [asOfDate].
     */
    fun completedYearsUntil(asOfDate: NuvoraDate): Int {
        if (asOfDate < this) return 0
        var years = asOfDate.year - this.year
        if (asOfDate.month < this.month || (asOfDate.month == this.month && asOfDate.day < this.day)) {
            years -= 1
        }
        return years.coerceAtLeast(0)
    }

    companion object {
        fun today(): NuvoraDate {
            val cal = Calendar.getInstance()
            return NuvoraDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun endOfMonth(year: Int, month: Int): NuvoraDate =
            NuvoraDate(year, month, daysInMonth(year, month))

        fun startOfMonth(year: Int, month: Int): NuvoraDate =
            NuvoraDate(year, month, 1)

        fun parseIsoOrNull(raw: String): NuvoraDate? {
            val trimmed = raw.trim()
            val parts = trimmed.split("-")
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            return if (isValidDate(y, m, d)) NuvoraDate(y, m, d) else null
        }

        fun parseFlexibleOrNull(raw: String): NuvoraDate? {
            val trimmed = raw.trim()
            parseIsoOrNull(trimmed)?.let { return it }
            val slashParts = trimmed.split("/")
            if (slashParts.size == 3) {
                val d = slashParts[0].toIntOrNull() ?: return null
                val m = slashParts[1].toIntOrNull() ?: return null
                val y = slashParts[2].toIntOrNull() ?: return null
                if (isValidDate(y, m, d)) return NuvoraDate(y, m, d)
            }
            return null
        }

        fun isValidDate(year: Int, month: Int, day: Int): Boolean {
            if (year !in 1950..2100) return false
            if (month !in 1..12) return false
            return day in 1..daysInMonth(year, month)
        }

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 0
        }

        private fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
    }
}
