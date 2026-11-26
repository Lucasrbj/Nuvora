package bo.nuvora.app.core.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object MoneyFormatter {

    const val INTERNAL_SCALE = 6
    const val DISPLAY_SCALE = 2
    val ROUNDING_MODE: RoundingMode = RoundingMode.HALF_UP

    private val spanishBoliviaSymbols = DecimalFormatSymbols(Locale.forLanguageTag("es-BO")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    fun round2(value: BigDecimal): BigDecimal =
        value.setScale(DISPLAY_SCALE, ROUNDING_MODE)

    fun roundInternal(value: BigDecimal): BigDecimal =
        value.setScale(INTERNAL_SCALE, ROUNDING_MODE)

    fun formatBs(value: BigDecimal): String {
        val rounded = round2(value)
        val absValue = rounded.abs()
        val formatter = DecimalFormat("#,##0.00", spanishBoliviaSymbols)
        val formattedNumber = formatter.format(absValue)
        return if (rounded < BigDecimal.ZERO) {
            "-Bs $formattedNumber"
        } else {
            "Bs $formattedNumber"
        }
    }

    fun formatPercent(fractionOrPercent: BigDecimal, isAlreadyPercentage: Boolean = true): String {
        val pct = if (isAlreadyPercentage) fractionOrPercent else fractionOrPercent.multiply(BigDecimal("100"))
        val rounded = round2(pct)
        val formatter = DecimalFormat("#,##0.00", spanishBoliviaSymbols)
        return "${formatter.format(rounded)}%"
    }

    fun formatDecimal(value: BigDecimal, decimals: Int = 2): String {
        val pattern = if (decimals <= 0) "#,##0" else "#,##0.${"0".repeat(decimals)}"
        val formatter = DecimalFormat(pattern, spanishBoliviaSymbols)
        return formatter.format(value.setScale(decimals, ROUNDING_MODE))
    }

    /**
     * Parses user-entered monetary strings supporting Bolivian/Spanish ("1.234,56" or "1234,56")
     * as well as standard decimal ("1234.56") input.
     */
    fun parseInput(raw: String): BigDecimal? {
        val trimmed = raw.trim()
            .replace("Bs", "", ignoreCase = true)
            .replace(" ", "")
        if (trimmed.isEmpty()) return null

        val normalized = when {
            trimmed.contains(',') && trimmed.contains('.') -> {
                // Assume dots are thousands separators and comma is decimal (es-BO)
                val lastDot = trimmed.lastIndexOf('.')
                val lastComma = trimmed.lastIndexOf(',')
                if (lastComma > lastDot) {
                    trimmed.replace(".", "").replace(',', '.')
                } else {
                    trimmed.replace(",", "")
                }
            }
            trimmed.contains(',') -> trimmed.replace(',', '.')
            else -> trimmed
        }

        return try {
            BigDecimal(normalized)
        } catch (_: NumberFormatException) {
            null
        }
    }
}
