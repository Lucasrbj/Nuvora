package bo.nuvora.app.domain.engine

import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.LineCategory
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.PayrollCalculationResult
import bo.nuvora.app.domain.models.PayrollConceptLine
import bo.nuvora.app.domain.models.PayrollRuleConfig
import bo.nuvora.app.domain.models.VacationSummary
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerInput
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import java.math.BigDecimal

/**
 * Independent Bolivian Payroll Calculation Engine (Nuvora Payroll Engine).
 * Operates exclusively with BigDecimal and has zero dependency on Android UI or Compose.
 */
class NuvoraPayrollEngine {

    private val hundred = BigDecimal("100")
    private val thirty = BigDecimal("30")
    private val eight = BigDecimal("8")
    private val twelve = BigDecimal("12")

    fun calculate(
        worker: WorkerInput,
        entry: MonthlyEntryInput,
        rules: PayrollRuleConfig = BolivianLaborRules.defaultRuleConfig(entry.periodYear)
    ): PayrollCalculationResult {
        require(worker.basicSalary > BigDecimal.ZERO) {
            "El haber básico del trabajador debe ser mayor a cero."
        }
        require(entry.workedDays in 0..30) {
            "Los días trabajados deben estar entre 0 y 30."
        }
        require(entry.unpaidAbsenceDays in 0..30) {
            "Las ausencias sin goce deben estar entre 0 y 30."
        }
        require(entry.overtimeDayHours >= BigDecimal.ZERO &&
            entry.nightHours >= BigDecimal.ZERO &&
            entry.holidayHours >= BigDecimal.ZERO &&
            entry.sundayHours >= BigDecimal.ZERO
        ) {
            "Las horas extraordinarias o especiales no pueden ser negativas."
        }
        require(entry.otherTaxableIncome >= BigDecimal.ZERO && entry.allowancesViaticos >= BigDecimal.ZERO) {
            "Los otros ingresos y viáticos no pueden ser negativos."
        }
        require(entry.advances >= BigDecimal.ZERO && entry.authorizedDeductions >= BigDecimal.ZERO) {
            "Los anticipos y descuentos no pueden ser negativos."
        }
        require(entry.rcIvaForm110TaxCredit >= BigDecimal.ZERO && entry.rcIvaPriorBalance >= BigDecimal.ZERO) {
            "Los créditos fiscales RC-IVA no pueden ser negativos."
        }
        require(entry.usedVacationDays >= BigDecimal.ZERO) {
            "Los días de vacación utilizados no pueden ser negativos."
        }

        val lines = mutableListOf<PayrollConceptLine>()
        val pendingReasons = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // Effective worked days in standard 30-day Bolivian payroll month
        val effectiveDays = if (entry.workedDays == 30 && entry.unpaidAbsenceDays > 0) {
            (30 - entry.unpaidAbsenceDays).coerceAtLeast(0)
        } else {
            entry.workedDays.coerceIn(0, 30)
        }

        // A1. Earned Basic Salary
        val earnedBasic = if (effectiveDays == 30) {
            MoneyFormatter.round2(worker.basicSalary)
        } else {
            val daily = worker.basicSalary.divide(thirty, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
            MoneyFormatter.round2(daily.multiply(BigDecimal(effectiveDays)))
        }
        lines += PayrollConceptLine(
            code = "ING_HABER_BASICO",
            category = LineCategory.INGRESO,
            name = "Haber básico mensual ($effectiveDays/30 días)",
            taxableBase = worker.basicSalary,
            percentageOrRate = "$effectiveDays/30 días",
            formulaDescription = if (effectiveDays == 30) "Haber básico completo" else "(Haber básico / 30) × $effectiveDays",
            amount = earnedBasic,
            normativeSource = "Ley General del Trabajo",
            normativeReference = "Art. 52 LGT",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "Haber pactado ${MoneyFormatter.formatBs(worker.basicSalary)} proporcional a $effectiveDays días = ${MoneyFormatter.formatBs(earnedBasic)}"
        )

        // A2. Bono de Antigüedad (D.S. 21060 Art. 60 + D.S. 23474)
        val periodEnd = NuvoraDate.endOfMonth(entry.periodYear, entry.periodMonth)
        val seniorityYears = worker.hireDate.completedYearsUntil(periodEnd)
        val seniorityPct = BolivianLaborRules.seniorityBonusPercentage(seniorityYears)
        val seniorityBase = when (worker.companyClassification) {
            CompanyClassification.GENERAL -> rules.smnAmount
            CompanyClassification.PRODUCTIVA -> rules.threeSmnAmount
        }
        val seniorityBonus = MoneyFormatter.round2(
            seniorityBase.multiply(seniorityPct).divide(hundred, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        )
        lines += PayrollConceptLine(
            code = "ING_BONO_ANTIGUEDAD",
            category = LineCategory.INGRESO,
            name = "Bono de antigüedad ($seniorityYears años)",
            taxableBase = seniorityBase,
            percentageOrRate = "${MoneyFormatter.formatDecimal(seniorityPct)}%",
            formulaDescription = "Base (${worker.companyClassification.smnMultiplier} SMN) × ${MoneyFormatter.formatDecimal(seniorityPct)}%",
            amount = seniorityBonus,
            normativeSource = "Gaceta Oficial — D.S. 21060 / D.S. 23474 / R.M. 088/26",
            normativeReference = "Art. 60 D.S. 21060",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "Antigüedad al ${periodEnd.toDisplayString()}: $seniorityYears años -> ${MoneyFormatter.formatDecimal(seniorityPct)}% sobre ${MoneyFormatter.formatBs(seniorityBase)} = ${MoneyFormatter.formatBs(seniorityBonus)}"
        )

        // A3. Horas Extraordinarias Diurnas (Art. 55 LGT)
        val ordinaryHourValue = worker.basicSalary
            .divide(thirty, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
            .divide(eight, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        val overtimeHourValue = ordinaryHourValue.multiply(rules.overtimeDayMultiplier)
        val overtimeDayAmount = MoneyFormatter.round2(overtimeHourValue.multiply(entry.overtimeDayHours))

        if (entry.overtimeDayHours > rules.overtimeMonthlyReferenceLimitHours) {
            warnings += "Horas extras diurnas (${MoneyFormatter.formatDecimal(entry.overtimeDayHours)} h) superan referencia habitual de 2 h/día (Art. 50 LGT)."
        }

        if (entry.overtimeDayHours > BigDecimal.ZERO) {
            val shiftVerified = worker.workShiftType == WorkShiftType.DIURNA_ORDINARIA
            if (!shiftVerified) {
                pendingReasons += "El trabajador tiene ${worker.workShiftType.label}; verificar divisor de jornada antes de liquidación definitiva."
            }
            lines += PayrollConceptLine(
                code = "ING_HORAS_EXTRAS_DIURNAS",
                category = LineCategory.INGRESO,
                name = "Horas extraordinarias diurnas (${MoneyFormatter.formatDecimal(entry.overtimeDayHours)} h)",
                taxableBase = worker.basicSalary,
                percentageOrRate = "Recargo 100% (×2)",
                formulaDescription = "(Haber básico / 30 / 8) × 2 × ${MoneyFormatter.formatDecimal(entry.overtimeDayHours)} h",
                amount = overtimeDayAmount,
                normativeSource = "Ley General del Trabajo",
                normativeReference = "Art. 55 LGT",
                validationStatus = if (shiftVerified) LegalValidationStatus.VERIFICADO else LegalValidationStatus.PROVISIONAL,
                calculationProcedure = "Hora ordinaria: ${MoneyFormatter.formatBs(ordinaryHourValue)} × 2 = ${MoneyFormatter.formatBs(overtimeHourValue)} × ${MoneyFormatter.formatDecimal(entry.overtimeDayHours)} h = ${MoneyFormatter.formatBs(overtimeDayAmount)}"
            )
        }

        // Special shift/holiday/Sunday items -> Flagged as REQUIERE_REVISION (never invented)
        if (entry.nightHours > BigDecimal.ZERO) {
            pendingReasons += "Horas nocturnas (${MoneyFormatter.formatDecimal(entry.nightHours)} h) pendientes de revisión por recargo diferenciado según actividad (D.S. 90 / Art. 46 LGT)."
            lines += PayrollConceptLine(
                code = "ING_HORAS_NOCTURNAS_PEND",
                category = LineCategory.INGRESO,
                name = "Horas nocturnas (${MoneyFormatter.formatDecimal(entry.nightHours)} h)",
                taxableBase = worker.basicSalary,
                percentageOrRate = "Pendiente (25%-50%)",
                formulaDescription = "Pendiente de validación según actividad económica y horario",
                amount = BigDecimal.ZERO.setScale(2),
                normativeSource = "Ley General del Trabajo / D.S. 90",
                normativeReference = "Art. 46 y 55 LGT",
                validationStatus = LegalValidationStatus.REQUIERE_REVISION,
                calculationProcedure = "No se aplicó fórmula automática porque el recargo nocturno depende de la actividad económica (${worker.economicActivity.label})."
            )
        }
        if (entry.holidayHours > BigDecimal.ZERO) {
            pendingReasons += "Feriados trabajados (${MoneyFormatter.formatDecimal(entry.holidayHours)} h) requieren revisión de respaldo de autorización y base exacta."
            lines += PayrollConceptLine(
                code = "ING_FERIADOS_PEND",
                category = LineCategory.INGRESO,
                name = "Feriados trabajados (${MoneyFormatter.formatDecimal(entry.holidayHours)} h)",
                taxableBase = worker.basicSalary,
                percentageOrRate = "Pendiente (Art. 55)",
                formulaDescription = "Pendiente de validación normativa de jornada en feriado",
                amount = BigDecimal.ZERO.setScale(2),
                normativeSource = "Ley General del Trabajo",
                normativeReference = "Art. 55 LGT",
                validationStatus = LegalValidationStatus.REQUIERE_REVISION,
                calculationProcedure = "Identificado como caso especial pendiente de revisión."
            )
        }
        if (entry.sundayHours > BigDecimal.ZERO) {
            pendingReasons += "Domingos trabajados (${MoneyFormatter.formatDecimal(entry.sundayHours)} h) requieren revisión de modalidad y descanso compensatorio."
            lines += PayrollConceptLine(
                code = "ING_DOMINGOS_PEND",
                category = LineCategory.INGRESO,
                name = "Domingos trabajados (${MoneyFormatter.formatDecimal(entry.sundayHours)} h)",
                taxableBase = worker.basicSalary,
                percentageOrRate = "Pendiente",
                formulaDescription = "Pendiente de verificación de descanso compensatorio o recargo dominical",
                amount = BigDecimal.ZERO.setScale(2),
                normativeSource = "Ley General del Trabajo",
                normativeReference = "Art. 42 y 55 LGT",
                validationStatus = LegalValidationStatus.REQUIERE_REVISION,
                calculationProcedure = "Identificado como caso especial pendiente de revisión."
            )
        }

        // A4. Other taxable income
        val otherIncome = MoneyFormatter.round2(entry.otherTaxableIncome)
        if (otherIncome > BigDecimal.ZERO) {
            lines += PayrollConceptLine(
                code = "ING_OTROS_REMUNERATIVOS",
                category = LineCategory.INGRESO,
                name = "Otros ingresos remunerativos computables",
                taxableBase = otherIncome,
                percentageOrRate = "100,00%",
                formulaDescription = "Importe computable declarado",
                amount = otherIncome,
                normativeSource = "Ley General del Trabajo / Ley 065",
                normativeReference = "Base Total Ganado",
                validationStatus = LegalValidationStatus.VERIFICADO,
                calculationProcedure = "Monto adicional computable integrado al Total Ganado: ${MoneyFormatter.formatBs(otherIncome)}"
            )
        }

        // Non-wage allowances / viáticos separated for tax treatment
        if (entry.allowancesViaticos > BigDecimal.ZERO) {
            pendingReasons += "Viáticos y refrigerios (${MoneyFormatter.formatBs(entry.allowancesViaticos)}) registrados por separado; verificar rendición de cuentas para tratamiento tributario RC-IVA."
            lines += PayrollConceptLine(
                code = "ING_VIATICOS_SEPARADOS",
                category = LineCategory.INGRESO,
                name = "Viáticos y refrigerios (tratamiento tributario separado)",
                taxableBase = entry.allowancesViaticos,
                percentageOrRate = "No computable SIP",
                formulaDescription = "Excluido de Total Ganado previsional sujeto a verificación RC-IVA",
                amount = MoneyFormatter.round2(entry.allowancesViaticos),
                normativeSource = "Servicio de Impuestos Nacionales",
                normativeReference = "D.S. 21531 RC-IVA",
                validationStatus = LegalValidationStatus.PROVISIONAL,
                calculationProcedure = "Registrado para control tributario separado; no sumado al haber cotizable al SIP."
            )
        }

        // Total Ganado
        val totalGanado = MoneyFormatter.round2(
            earnedBasic.add(seniorityBonus).add(overtimeDayAmount).add(otherIncome)
        )

        // B1. Retención SIP (12,71%)
        val sipCotizacion = pctOf(totalGanado, rules.sipCotizacionPct)
        val sipRiesgoComun = pctOf(totalGanado, rules.sipRiesgoComunPct)
        val sipSolidario = pctOf(totalGanado, rules.sipSolidarioAseguradoPct)
        val sipComision = pctOf(totalGanado, rules.sipComisionPct)
        val sipTotal = MoneyFormatter.round2(
            sipCotizacion.add(sipRiesgoComun).add(sipSolidario).add(sipComision)
        )

        lines += PayrollConceptLine(
            code = "RET_SIP_COTIZACION",
            category = LineCategory.RETENCION_LABORAL,
            name = "SIP — Cotización mensual",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.sipCotizacionPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.sipCotizacionPct)}%",
            amount = sipCotizacion,
            normativeSource = "Gestora Pública — Ley N° 065",
            normativeReference = "Art. 88 Ley 065",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.sipCotizacionPct)}% = ${MoneyFormatter.formatBs(sipCotizacion)}"
        )
        lines += PayrollConceptLine(
            code = "RET_SIP_RIESGO_COMUN",
            category = LineCategory.RETENCION_LABORAL,
            name = "SIP — Prima por riesgo común",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.sipRiesgoComunPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.sipRiesgoComunPct)}%",
            amount = sipRiesgoComun,
            normativeSource = "Gestora Pública — Ley N° 065",
            normativeReference = "Art. 83 y 88 Ley 065",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.sipRiesgoComunPct)}% = ${MoneyFormatter.formatBs(sipRiesgoComun)}"
        )
        lines += PayrollConceptLine(
            code = "RET_SIP_SOLIDARIO",
            category = LineCategory.RETENCION_LABORAL,
            name = "SIP — Aporte solidario del asegurado",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.sipSolidarioAseguradoPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.sipSolidarioAseguradoPct)}%",
            amount = sipSolidario,
            normativeSource = "Gestora Pública — Ley N° 065",
            normativeReference = "Art. 87 Ley 065",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.sipSolidarioAseguradoPct)}% = ${MoneyFormatter.formatBs(sipSolidario)}"
        )
        lines += PayrollConceptLine(
            code = "RET_SIP_COMISION",
            category = LineCategory.RETENCION_LABORAL,
            name = "SIP — Comisión Gestora Pública",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.sipComisionPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.sipComisionPct)}%",
            amount = sipComision,
            normativeSource = "Gestora Pública — Ley N° 065",
            normativeReference = "Art. 151 Ley 065",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.sipComisionPct)}% = ${MoneyFormatter.formatBs(sipComision)}"
        )

        // B2. Aporte Nacional Solidario (Acumulado por tramos)
        val ansTramo1 = if (totalGanado > rules.ansBracket1Threshold) {
            pctOf(totalGanado.subtract(rules.ansBracket1Threshold), rules.ansBracket1Pct)
        } else BigDecimal.ZERO.setScale(2)
        val ansTramo2 = if (totalGanado > rules.ansBracket2Threshold) {
            pctOf(totalGanado.subtract(rules.ansBracket2Threshold), rules.ansBracket2Pct)
        } else BigDecimal.ZERO.setScale(2)
        val ansTramo3 = if (totalGanado > rules.ansBracket3Threshold) {
            pctOf(totalGanado.subtract(rules.ansBracket3Threshold), rules.ansBracket3Pct)
        } else BigDecimal.ZERO.setScale(2)
        val ansTotal = MoneyFormatter.round2(ansTramo1.add(ansTramo2).add(ansTramo3))

        if (ansTotal > BigDecimal.ZERO) {
            val detailParts = buildList {
                if (ansTramo1 > BigDecimal.ZERO) add("T1(>13k): ${MoneyFormatter.formatBs(ansTramo1)}")
                if (ansTramo2 > BigDecimal.ZERO) add("T2(>25k): ${MoneyFormatter.formatBs(ansTramo2)}")
                if (ansTramo3 > BigDecimal.ZERO) add("T3(>35k): ${MoneyFormatter.formatBs(ansTramo3)}")
            }.joinToString(" + ")
            lines += PayrollConceptLine(
                code = "RET_ANS",
                category = LineCategory.RETENCION_LABORAL,
                name = "Aporte Nacional Solidario (ANS)",
                taxableBase = totalGanado,
                percentageOrRate = "1,15% / 5,74% / 11,48%",
                formulaDescription = "Suma acumulada de excedentes > 13.000, > 25.000 y > 35.000",
                amount = ansTotal,
                normativeSource = "Gaceta Oficial / Gestora Pública",
                normativeReference = "Ley N° 065 y Ley N° 1582",
                validationStatus = LegalValidationStatus.VERIFICADO,
                calculationProcedure = "$detailParts = ${MoneyFormatter.formatBs(ansTotal)}"
            )
        }

        // B3. RC-IVA (Procedimiento Planilla Tributaria SIN)
        val sueldoNeto = totalGanado.subtract(sipTotal).subtract(ansTotal).max(BigDecimal.ZERO)
        val minNonTaxable = rules.smnAmount.multiply(BigDecimal(rules.rcIvaMinNonTaxableSmnCount))
        val rcIvaBaseImponible = MoneyFormatter.round2(sueldoNeto.subtract(minNonTaxable).max(BigDecimal.ZERO))
        val rcIvaImpuesto13 = pctOf(rcIvaBaseImponible, rules.rcIvaRatePct)
        val credit1Smn = pctOf(
            rules.smnAmount.multiply(BigDecimal(rules.rcIvaTaxCreditSmnCount)),
            rules.rcIvaRatePct
        )
        val taxAfterSmnCredit = if (rcIvaImpuesto13 > BigDecimal.ZERO) {
            rcIvaImpuesto13.subtract(credit1Smn).max(BigDecimal.ZERO)
        } else {
            BigDecimal.ZERO.setScale(2)
        }
        val availablePersonalCredits = MoneyFormatter.round2(
            entry.rcIvaForm110TaxCredit.add(entry.rcIvaPriorBalance)
        )
        val rcIvaNetPayable: BigDecimal
        val rcIvaNewCarryForward: BigDecimal
        if (taxAfterSmnCredit > availablePersonalCredits) {
            rcIvaNetPayable = MoneyFormatter.round2(taxAfterSmnCredit.subtract(availablePersonalCredits))
            rcIvaNewCarryForward = BigDecimal.ZERO.setScale(2)
        } else {
            rcIvaNetPayable = BigDecimal.ZERO.setScale(2)
            rcIvaNewCarryForward = MoneyFormatter.round2(availablePersonalCredits.subtract(taxAfterSmnCredit))
        }

        lines += PayrollConceptLine(
            code = "RET_RC_IVA",
            category = LineCategory.RETENCION_LABORAL,
            name = "RC-IVA neto retenido (Planilla Tributaria)",
            taxableBase = rcIvaBaseImponible,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.rcIvaRatePct)}% s/ neto",
            formulaDescription = "13% × max(0, Sueldo Neto - 2 SMN) - Créd. 1 SMN - Form. 110 - Saldo ant.",
            amount = rcIvaNetPayable,
            normativeSource = "Servicio de Impuestos Nacionales (SIN)",
            normativeReference = "Ley 843 / D.S. 21531",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "Sueldo neto: ${MoneyFormatter.formatBs(sueldoNeto)} | Mín. no imp. (2 SMN): ${MoneyFormatter.formatBs(minNonTaxable)} | Base: ${MoneyFormatter.formatBs(rcIvaBaseImponible)} | Imp. 13%: ${MoneyFormatter.formatBs(rcIvaImpuesto13)} | Créd. 1 SMN: ${MoneyFormatter.formatBs(credit1Smn)} | Form.110+Saldo: ${MoneyFormatter.formatBs(availablePersonalCredits)} -> Retenido: ${MoneyFormatter.formatBs(rcIvaNetPayable)} (Saldo sig.: ${MoneyFormatter.formatBs(rcIvaNewCarryForward)})"
        )

        // B4. Advances & Authorized deductions
        val advancesRounded = MoneyFormatter.round2(entry.advances)
        if (advancesRounded > BigDecimal.ZERO) {
            lines += PayrollConceptLine(
                code = "RET_ANTICIPOS",
                category = LineCategory.RETENCION_LABORAL,
                name = "Anticipos de sueldo",
                taxableBase = advancesRounded,
                percentageOrRate = "Descuento directo",
                formulaDescription = "Anticipo otorgado al trabajador en el período",
                amount = advancesRounded,
                normativeSource = "Acuerdo interno / Planilla",
                normativeReference = "Control de anticipos",
                validationStatus = LegalValidationStatus.VERIFICADO,
                calculationProcedure = "Descuento de anticipo registrado: ${MoneyFormatter.formatBs(advancesRounded)}"
            )
        }
        val authDeductionsRounded = MoneyFormatter.round2(entry.authorizedDeductions)
        if (authDeductionsRounded > BigDecimal.ZERO) {
            lines += PayrollConceptLine(
                code = "RET_DESCUENTOS_AUTORIZADOS",
                category = LineCategory.RETENCION_LABORAL,
                name = "Otros descuentos autorizados",
                taxableBase = authDeductionsRounded,
                percentageOrRate = "Descuento directo",
                formulaDescription = "Descuento expresamente autorizado",
                amount = authDeductionsRounded,
                normativeSource = "Ley General del Trabajo",
                normativeReference = "Autorización expresa",
                validationStatus = LegalValidationStatus.VERIFICADO,
                calculationProcedure = "Descuento autorizado: ${MoneyFormatter.formatBs(authDeductionsRounded)}"
            )
        }

        val otherDeductionsTotal = MoneyFormatter.round2(advancesRounded.add(authDeductionsRounded))
        val totalLaborDeductions = MoneyFormatter.round2(
            sipTotal.add(ansTotal).add(rcIvaNetPayable).add(otherDeductionsTotal)
        )

        // C. Líquido Pagable
        val netPayable = MoneyFormatter.round2(totalGanado.subtract(totalLaborDeductions))
        if (netPayable < BigDecimal.ZERO) {
            warnings += "El líquido pagable resulta negativo (${MoneyFormatter.formatBs(netPayable)}); verificar anticipos y descuentos."
        }
        lines += PayrollConceptLine(
            code = "LIQ_PAGABLE",
            category = LineCategory.LIQUIDO_PAGABLE,
            name = "Líquido pagable al trabajador",
            taxableBase = totalGanado,
            percentageOrRate = "Neto",
            formulaDescription = "Total Ganado - SIP - ANS - RC-IVA neto - Otros descuentos",
            amount = netPayable,
            normativeSource = "Normativa Laboral Boliviana",
            normativeReference = "Liquidación mensual",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} - ${MoneyFormatter.formatBs(totalLaborDeductions)} = ${MoneyFormatter.formatBs(netPayable)}"
        )

        // D. Cargas Patronales (17,21% referencia ordinaria + minero solo si corresponde)
        val empCns = pctOf(totalGanado, rules.employerCnsPct)
        val empRiesgo = pctOf(totalGanado, rules.employerRiesgoProfesionalPct)
        val empProvivienda = pctOf(totalGanado, rules.employerProviviendaPct)
        val empSolidario = pctOf(totalGanado, rules.employerSolidarioPatronalPct)
        val applyMining = worker.economicActivity == EconomicActivity.MINERIA_METALURGIA &&
            rules.enableMiningExtraForMiningActivity
        val empMining = if (applyMining) pctOf(totalGanado, rules.employerMiningExtraPct) else BigDecimal.ZERO.setScale(2)
        val employerChargesTotal = MoneyFormatter.round2(
            empCns.add(empRiesgo).add(empProvivienda).add(empSolidario).add(empMining)
        )

        lines += PayrollConceptLine(
            code = "PAT_CNS",
            category = LineCategory.CARGA_PATRONAL,
            name = "Seguro Social a Corto Plazo (CNS)",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.employerCnsPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.employerCnsPct)}%",
            amount = empCns,
            normativeSource = "Caja Nacional de Salud",
            normativeReference = "D.S. 21637",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.employerCnsPct)}% = ${MoneyFormatter.formatBs(empCns)}"
        )
        lines += PayrollConceptLine(
            code = "PAT_RIESGO_PROFESIONAL",
            category = LineCategory.CARGA_PATRONAL,
            name = "Prima por riesgo profesional",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.employerRiesgoProfesionalPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.employerRiesgoProfesionalPct)}%",
            amount = empRiesgo,
            normativeSource = "Gestora Pública — Ley N° 065",
            normativeReference = "Art. 84 Ley 065",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.employerRiesgoProfesionalPct)}% = ${MoneyFormatter.formatBs(empRiesgo)}"
        )
        lines += PayrollConceptLine(
            code = "PAT_PROVIVIENDA",
            category = LineCategory.CARGA_PATRONAL,
            name = "Fondo de Vivienda (Provivienda)",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.employerProviviendaPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.employerProviviendaPct)}%",
            amount = empProvivienda,
            normativeSource = "Ministerio de Economía",
            normativeReference = "D.S. 25958",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.employerProviviendaPct)}% = ${MoneyFormatter.formatBs(empProvivienda)}"
        )
        lines += PayrollConceptLine(
            code = "PAT_SOLIDARIO",
            category = LineCategory.CARGA_PATRONAL,
            name = "Aporte Patronal Solidario",
            taxableBase = totalGanado,
            percentageOrRate = "${MoneyFormatter.formatDecimal(rules.employerSolidarioPatronalPct)}%",
            formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.employerSolidarioPatronalPct)}%",
            amount = empSolidario,
            normativeSource = "Gestora Pública",
            normativeReference = "Ley 065 / Ley 1582",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.employerSolidarioPatronalPct)}% = ${MoneyFormatter.formatBs(empSolidario)}"
        )
        if (applyMining) {
            lines += PayrollConceptLine(
                code = "PAT_MINERO",
                category = LineCategory.CARGA_PATRONAL,
                name = "Aporte Solidario Minero-Metalúrgico",
                taxableBase = totalGanado,
                percentageOrRate = "${MoneyFormatter.formatDecimal(rules.employerMiningExtraPct)}%",
                formulaDescription = "Total Ganado × ${MoneyFormatter.formatDecimal(rules.employerMiningExtraPct)}%",
                amount = empMining,
                normativeSource = "Gestora Pública",
                normativeReference = "Art. 87 inc. d Ley 065",
                validationStatus = LegalValidationStatus.VERIFICADO,
                calculationProcedure = "Aplica por actividad Minería y Metalurgia: ${MoneyFormatter.formatBs(totalGanado)} × ${MoneyFormatter.formatDecimal(rules.employerMiningExtraPct)}% = ${MoneyFormatter.formatBs(empMining)}"
            )
        }

        // E. Provisiones de Beneficios Sociales (separadas, sin duplicar vacaciones)
        val aguinaldoBase = when {
            worker.workerType == WorkerType.EMPLEADO && entry.lastThreeMonthsAvgSalary != null && entry.lastThreeMonthsAvgSalary > BigDecimal.ZERO ->
                MoneyFormatter.round2(entry.lastThreeMonthsAvgSalary)
            else -> totalGanado
        }
        val aguinaldoProvision = MoneyFormatter.round2(
            aguinaldoBase.divide(rules.aguinaldoMonthlyDivisor, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        )
        val indemnizacionProvision = MoneyFormatter.round2(
            totalGanado.divide(rules.indemnizacionMonthlyDivisor, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        )
        val provisionsTotal = MoneyFormatter.round2(aguinaldoProvision.add(indemnizacionProvision))

        lines += PayrollConceptLine(
            code = "PROV_AGUINALDO",
            category = LineCategory.PROVISION,
            name = "Provisión mensual — Aguinaldo",
            taxableBase = aguinaldoBase,
            percentageOrRate = "1/12 (8,33%)",
            formulaDescription = "Base aplicable al aguinaldo / 12",
            amount = aguinaldoProvision,
            normativeSource = "Ministerio de Trabajo",
            normativeReference = "Ley de 18/12/1944",
            validationStatus = if (worker.workerType == WorkerType.EMPLEADO && entry.lastThreeMonthsAvgSalary == null) {
                LegalValidationStatus.PROVISIONAL
            } else LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(aguinaldoBase)} / 12 = ${MoneyFormatter.formatBs(aguinaldoProvision)}" +
                if (worker.workerType == WorkerType.EMPLEADO && entry.lastThreeMonthsAvgSalary == null) {
                    " (estimado mensual; liquidación definitiva usa promedio de últimos 3 meses)"
                } else ""
        )
        lines += PayrollConceptLine(
            code = "PROV_INDEMNIZACION",
            category = LineCategory.PROVISION,
            name = "Provisión mensual — Indemnización",
            taxableBase = totalGanado,
            percentageOrRate = "1/12 (8,33%)",
            formulaDescription = "Base indemnizable (Total Ganado) / 12",
            amount = indemnizacionProvision,
            normativeSource = "Ministerio de Trabajo",
            normativeReference = "Art. 13 LGT / D.S. 110",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} / 12 = ${MoneyFormatter.formatBs(indemnizacionProvision)} (1/12 + 1/12 = 16,67% redondeado)"
        )

        // Vacaciones (registro separado, NO sumado dos veces al costo total)
        val annualVacationDays = BolivianLaborRules.vacationDaysEntitlement(seniorityYears)
        val generatedVacationDaysPeriod = if (annualVacationDays > 0) {
            BigDecimal(annualVacationDays).divide(twelve, 2, MoneyFormatter.ROUNDING_MODE)
        } else BigDecimal.ZERO.setScale(2)
        val availableVacationDays = BigDecimal(annualVacationDays).setScale(2)
        val usedVacation = entry.usedVacationDays.max(BigDecimal.ZERO).setScale(2, MoneyFormatter.ROUNDING_MODE)
        if (usedVacation > availableVacationDays) {
            warnings += "Vacaciones utilizadas (${MoneyFormatter.formatDecimal(usedVacation)} d) superan el derecho anual disponible (${MoneyFormatter.formatDecimal(availableVacationDays)} d)."
        }
        val pendingVacation = availableVacationDays.subtract(usedVacation).max(BigDecimal.ZERO.setScale(2))
        val dailyRate = totalGanado.divide(thirty, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        val liquidableVacation = MoneyFormatter.round2(dailyRate.multiply(pendingVacation))

        val vacationSummary = VacationSummary(
            yearsOfService = seniorityYears,
            annualEntitlementDays = annualVacationDays,
            generatedDaysInPeriod = generatedVacationDaysPeriod,
            availableDays = availableVacationDays,
            usedDays = usedVacation,
            pendingDays = pendingVacation,
            liquidableEstimatedAmount = liquidableVacation,
            validationStatus = LegalValidationStatus.VERIFICADO,
            note = "Escala Art. 44 LGT / D.S. 17288 (1-4 años: 15d, 5-9 años: 20d, >=10 años: 30d). Registrado por separado sin duplicar en el costo mensual."
        )

        // F. Costo Total Empresa
        val directEmployerCost = MoneyFormatter.round2(totalGanado.add(employerChargesTotal))
        val totalEmployerCost = MoneyFormatter.round2(directEmployerCost.add(provisionsTotal))

        lines += PayrollConceptLine(
            code = "COSTO_DIRECTO_EMPRESA",
            category = LineCategory.COSTO_EMPRESA,
            name = "Costo directo empresa",
            taxableBase = totalGanado,
            percentageOrRate = "TG + Cargas",
            formulaDescription = "Total Ganado + Cargas Patronales",
            amount = directEmployerCost,
            normativeSource = "Criterio contable Nuvora",
            normativeReference = "Costo directo mensual",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(totalGanado)} + ${MoneyFormatter.formatBs(employerChargesTotal)} = ${MoneyFormatter.formatBs(directEmployerCost)}"
        )
        lines += PayrollConceptLine(
            code = "COSTO_TOTAL_EMPRESA",
            category = LineCategory.COSTO_EMPRESA,
            name = "Costo económico estimado total empresa",
            taxableBase = directEmployerCost,
            percentageOrRate = "Directo + Prov.",
            formulaDescription = "Total Ganado + Cargas Patronales + Provisiones (Aguinaldo + Indemnización)",
            amount = totalEmployerCost,
            normativeSource = "Criterio contable Nuvora / LGT",
            normativeReference = "Costo total mensual",
            validationStatus = LegalValidationStatus.VERIFICADO,
            calculationProcedure = "${MoneyFormatter.formatBs(directEmployerCost)} + ${MoneyFormatter.formatBs(provisionsTotal)} = ${MoneyFormatter.formatBs(totalEmployerCost)}"
        )

        return PayrollCalculationResult(
            workerId = worker.id,
            workerName = worker.fullName,
            workerDocumentId = worker.documentId,
            periodYear = entry.periodYear,
            periodMonth = entry.periodMonth,
            lines = lines,
            effectiveDays = effectiveDays,
            earnedBasicSalary = earnedBasic,
            seniorityYears = seniorityYears,
            seniorityPercentage = seniorityPct,
            seniorityBonus = seniorityBonus,
            overtimeDayAmount = overtimeDayAmount,
            otherIncomeAmount = otherIncome,
            totalGanado = totalGanado,
            sipCotizacion = sipCotizacion,
            sipRiesgoComun = sipRiesgoComun,
            sipSolidario = sipSolidario,
            sipComision = sipComision,
            sipTotal = sipTotal,
            ansTotal = ansTotal,
            rcIvaBaseImponible = rcIvaBaseImponible,
            rcIvaImpuesto13 = rcIvaImpuesto13,
            rcIvaNetPayable = rcIvaNetPayable,
            rcIvaNewCarryForwardBalance = rcIvaNewCarryForward,
            otherDeductionsTotal = otherDeductionsTotal,
            totalLaborDeductions = totalLaborDeductions,
            netPayable = netPayable,
            employerCns = empCns,
            employerRiesgoProfesional = empRiesgo,
            employerProvivienda = empProvivienda,
            employerSolidarioPatronal = empSolidario,
            employerMiningExtra = empMining,
            employerChargesTotal = employerChargesTotal,
            aguinaldoProvision = aguinaldoProvision,
            indemnizacionProvision = indemnizacionProvision,
            provisionsTotal = provisionsTotal,
            directEmployerCost = directEmployerCost,
            totalEmployerCost = totalEmployerCost,
            vacationSummary = vacationSummary,
            hasPendingReviewItems = pendingReasons.isNotEmpty(),
            pendingReviewReasons = pendingReasons,
            validationWarnings = warnings,
            ruleVersionUsed = rules.version
        )
    }

    private fun pctOf(base: BigDecimal, percentage: BigDecimal): BigDecimal =
        MoneyFormatter.round2(
            base.multiply(percentage).divide(hundred, MoneyFormatter.INTERNAL_SCALE, MoneyFormatter.ROUNDING_MODE)
        )
}
