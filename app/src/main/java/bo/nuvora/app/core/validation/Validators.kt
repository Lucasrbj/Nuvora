package bo.nuvora.app.core.validation

import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.money.MoneyFormatter
import java.math.BigDecimal

sealed class ValidationOutcome {
    data object Valid : ValidationOutcome()
    data class Invalid(val errors: List<String>) : ValidationOutcome()
}

object Validators {

    fun validateWorker(
        fullName: String,
        documentId: String,
        hireDateRaw: String,
        basicSalaryRaw: String,
        existingDocumentIds: Set<String>
    ): ValidationOutcome {
        val errors = mutableListOf<String>()

        if (fullName.trim().length < 3) {
            errors += "El nombre completo es obligatorio (mínimo 3 caracteres)."
        }

        val normalizedDoc = documentId.trim().uppercase()
        if (normalizedDoc.isEmpty()) {
            errors += "El número de identificación (CI) es obligatorio."
        } else if (normalizedDoc in existingDocumentIds.map { it.trim().uppercase() }) {
            errors += "Ya existe un trabajador registrado con el documento $normalizedDoc."
        }

        val parsedDate = NuvoraDate.parseFlexibleOrNull(hireDateRaw)
        if (parsedDate == null) {
            errors += "Fecha de ingreso inválida. Utilice el formato AAAA-MM-DD o DD/MM/AAAA."
        }

        val parsedSalary = MoneyFormatter.parseInput(basicSalaryRaw)
        if (parsedSalary == null) {
            errors += "El haber básico debe ser un importe numérico válido."
        } else if (parsedSalary < BigDecimal.ZERO) {
            errors += "El haber básico no puede ser negativo."
        } else if (parsedSalary.compareTo(BigDecimal.ZERO) == 0) {
            errors += "El haber básico no puede ser igual a cero."
        }

        return if (errors.isEmpty()) ValidationOutcome.Valid else ValidationOutcome.Invalid(errors)
    }

    fun validateNonNegativeDecimal(raw: String, fieldLabel: String, allowZero: Boolean = true): String? {
        if (raw.isBlank()) return null
        val parsed = MoneyFormatter.parseInput(raw)
            ?: return "$fieldLabel debe ser un valor numérico válido."
        if (parsed < BigDecimal.ZERO) {
            return "$fieldLabel no puede ser negativo."
        }
        if (!allowZero && parsed.compareTo(BigDecimal.ZERO) == 0) {
            return "$fieldLabel debe ser mayor a cero."
        }
        return null
    }

    fun validatePercentage(value: BigDecimal, fieldLabel: String): String? {
        if (value < BigDecimal.ZERO || value > BigDecimal("100")) {
            return "$fieldLabel debe estar entre 0% y 100%."
        }
        return null
    }

    fun validateWorkedDays(workedDays: Int, unpaidAbsenceDays: Int): String? {
        if (workedDays !in 0..30) return "Los días trabajados deben estar entre 0 y 30."
        if (unpaidAbsenceDays !in 0..30) return "Las ausencias sin goce deben estar entre 0 y 30."
        if (workedDays == 0 && unpaidAbsenceDays == 0) {
            return "El trabajador debe tener días trabajados o ausencias justificadas en el período."
        }
        return null
    }
}
