package bo.nuvora.app.domain.models

import bo.nuvora.app.core.common.NuvoraDate
import java.math.BigDecimal

data class RuleParameter(
    val code: String,
    val name: String,
    val source: String,
    val norm: String,
    val article: String,
    val publicationDate: String,
    val effectiveDate: String,
    val taxBaseDescription: String,
    val percentageOrValue: BigDecimal,
    val isMonetaryValue: Boolean,
    val applicationConditions: String,
    val validationStatus: LegalValidationStatus,
    val version: Int
)

data class PayrollRuleConfig(
    val version: Int = 1,
    val managementYear: Int = 2026,
    val smnAmount: BigDecimal = BigDecimal("3300.00"),
    val sipCotizacionPct: BigDecimal = BigDecimal("10.00"),
    val sipRiesgoComunPct: BigDecimal = BigDecimal("1.71"),
    val sipSolidarioAseguradoPct: BigDecimal = BigDecimal("0.50"),
    val sipComisionPct: BigDecimal = BigDecimal("0.50"),
    val ansBracket1Threshold: BigDecimal = BigDecimal("13000.00"),
    val ansBracket1Pct: BigDecimal = BigDecimal("1.15"),
    val ansBracket2Threshold: BigDecimal = BigDecimal("25000.00"),
    val ansBracket2Pct: BigDecimal = BigDecimal("5.74"),
    val ansBracket3Threshold: BigDecimal = BigDecimal("35000.00"),
    val ansBracket3Pct: BigDecimal = BigDecimal("11.48"),
    val rcIvaRatePct: BigDecimal = BigDecimal("13.00"),
    val rcIvaMinNonTaxableSmnCount: Int = 2,
    val rcIvaTaxCreditSmnCount: Int = 1,
    val employerCnsPct: BigDecimal = BigDecimal("10.00"),
    val employerRiesgoProfesionalPct: BigDecimal = BigDecimal("1.71"),
    val employerProviviendaPct: BigDecimal = BigDecimal("2.00"),
    val employerSolidarioPatronalPct: BigDecimal = BigDecimal("3.50"),
    val employerMiningExtraPct: BigDecimal = BigDecimal("2.00"),
    val enableMiningExtraForMiningActivity: Boolean = false,
    val overtimeDayMultiplier: BigDecimal = BigDecimal("2.00"),
    val overtimeMonthlyReferenceLimitHours: BigDecimal = BigDecimal("50.00"),
    val aguinaldoMonthlyDivisor: BigDecimal = BigDecimal("12"),
    val indemnizacionMonthlyDivisor: BigDecimal = BigDecimal("12"),
    val historicalCombinedProvisionNotePct: BigDecimal = BigDecimal("16.66"),
    val parametersMetadata: List<RuleParameter> = emptyList()
) {
    val threeSmnAmount: BigDecimal
        get() = smnAmount.multiply(BigDecimal("3"))

    val totalSipPct: BigDecimal
        get() = sipCotizacionPct
            .add(sipRiesgoComunPct)
            .add(sipSolidarioAseguradoPct)
            .add(sipComisionPct)

    val totalOrdinaryEmployerChargesPct: BigDecimal
        get() = employerCnsPct
            .add(employerRiesgoProfesionalPct)
            .add(employerProviviendaPct)
            .add(employerSolidarioPatronalPct)
}

data class WorkerInput(
    val id: Long,
    val fullName: String,
    val documentId: String,
    val hireDate: NuvoraDate,
    val basicSalary: BigDecimal,
    val workerType: WorkerType,
    val companyClassification: CompanyClassification,
    val economicActivity: EconomicActivity,
    val workShiftType: WorkShiftType,
    val status: WorkerStatus,
    val retirementDate: NuvoraDate? = null
)

data class MonthlyEntryInput(
    val periodYear: Int,
    val periodMonth: Int,
    val workedDays: Int = 30,
    val unpaidAbsenceDays: Int = 0,
    val overtimeDayHours: BigDecimal = BigDecimal.ZERO,
    val nightHours: BigDecimal = BigDecimal.ZERO,
    val holidayHours: BigDecimal = BigDecimal.ZERO,
    val sundayHours: BigDecimal = BigDecimal.ZERO,
    val otherTaxableIncome: BigDecimal = BigDecimal.ZERO,
    val allowancesViaticos: BigDecimal = BigDecimal.ZERO,
    val advances: BigDecimal = BigDecimal.ZERO,
    val authorizedDeductions: BigDecimal = BigDecimal.ZERO,
    val rcIvaForm110TaxCredit: BigDecimal = BigDecimal.ZERO,
    val rcIvaPriorBalance: BigDecimal = BigDecimal.ZERO,
    val usedVacationDays: BigDecimal = BigDecimal.ZERO,
    val lastThreeMonthsAvgSalary: BigDecimal? = null
)

data class PayrollConceptLine(
    val code: String,
    val category: LineCategory,
    val name: String,
    val taxableBase: BigDecimal,
    val percentageOrRate: String,
    val formulaDescription: String,
    val amount: BigDecimal,
    val normativeSource: String,
    val normativeReference: String,
    val validationStatus: LegalValidationStatus,
    val calculationProcedure: String
)

data class VacationSummary(
    val yearsOfService: Int,
    val annualEntitlementDays: Int,
    val generatedDaysInPeriod: BigDecimal,
    val availableDays: BigDecimal,
    val usedDays: BigDecimal,
    val pendingDays: BigDecimal,
    val liquidableEstimatedAmount: BigDecimal,
    val validationStatus: LegalValidationStatus,
    val note: String
)

data class PayrollCalculationResult(
    val workerId: Long,
    val workerName: String,
    val workerDocumentId: String,
    val periodYear: Int,
    val periodMonth: Int,
    val lines: List<PayrollConceptLine>,
    val effectiveDays: Int,
    val earnedBasicSalary: BigDecimal,
    val seniorityYears: Int,
    val seniorityPercentage: BigDecimal,
    val seniorityBonus: BigDecimal,
    val overtimeDayAmount: BigDecimal,
    val otherIncomeAmount: BigDecimal,
    val totalGanado: BigDecimal,
    val sipCotizacion: BigDecimal,
    val sipRiesgoComun: BigDecimal,
    val sipSolidario: BigDecimal,
    val sipComision: BigDecimal,
    val sipTotal: BigDecimal,
    val ansTotal: BigDecimal,
    val rcIvaBaseImponible: BigDecimal,
    val rcIvaImpuesto13: BigDecimal,
    val rcIvaNetPayable: BigDecimal,
    val rcIvaNewCarryForwardBalance: BigDecimal,
    val otherDeductionsTotal: BigDecimal,
    val totalLaborDeductions: BigDecimal,
    val netPayable: BigDecimal,
    val employerCns: BigDecimal,
    val employerRiesgoProfesional: BigDecimal,
    val employerProvivienda: BigDecimal,
    val employerSolidarioPatronal: BigDecimal,
    val employerMiningExtra: BigDecimal,
    val employerChargesTotal: BigDecimal,
    val aguinaldoProvision: BigDecimal,
    val indemnizacionProvision: BigDecimal,
    val provisionsTotal: BigDecimal,
    val directEmployerCost: BigDecimal,
    val totalEmployerCost: BigDecimal,
    val vacationSummary: VacationSummary,
    val hasPendingReviewItems: Boolean,
    val pendingReviewReasons: List<String>,
    val validationWarnings: List<String>,
    val ruleVersionUsed: Int
)
