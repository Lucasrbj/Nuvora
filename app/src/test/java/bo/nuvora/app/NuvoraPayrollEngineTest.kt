package bo.nuvora.app

import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.core.validation.ValidationOutcome
import bo.nuvora.app.core.validation.Validators
import bo.nuvora.app.domain.engine.NuvoraPayrollEngine
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerInput
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class NuvoraPayrollEngineTest {

    private val engine = NuvoraPayrollEngine()
    private val rules2026 = BolivianLaborRules.defaultRuleConfig(2026)

    private fun worker(
        hireDate: NuvoraDate = NuvoraDate(2025, 6, 1),
        basicSalary: BigDecimal = BigDecimal("5000.00"),
        classification: CompanyClassification = CompanyClassification.GENERAL,
        activity: EconomicActivity = EconomicActivity.COMERCIO_SERVICIOS,
        type: WorkerType = WorkerType.EMPLEADO
    ) = WorkerInput(
        id = 1L,
        fullName = "Juan Pérez",
        documentId = "4567890 LP",
        hireDate = hireDate,
        basicSalary = basicSalary,
        workerType = type,
        companyClassification = classification,
        economicActivity = activity,
        workShiftType = WorkShiftType.DIURNA_ORDINARIA,
        status = WorkerStatus.ACTIVO
    )

    private fun entry(
        overtimeDayHours: BigDecimal = BigDecimal.ZERO,
        nightHours: BigDecimal = BigDecimal.ZERO,
        form110: BigDecimal = BigDecimal.ZERO,
        priorBalance: BigDecimal = BigDecimal.ZERO,
        avg3m: BigDecimal? = null
    ) = MonthlyEntryInput(
        periodYear = 2026,
        periodMonth = 12,
        workedDays = 30,
        overtimeDayHours = overtimeDayHours,
        nightHours = nightHours,
        rcIvaForm110TaxCredit = form110,
        rcIvaPriorBalance = priorBalance,
        lastThreeMonthsAvgSalary = avg3m
    )

    private fun assertBs(expected: String, actual: BigDecimal) {
        assertEquals(BigDecimal(expected), actual)
    }

    @Test
    fun `caso 1 trabajador con menos de dos anos recibe 0 pct bono antiguedad`() {
        val res = engine.calculate(worker(hireDate = NuvoraDate(2025, 6, 1)), entry(), rules2026)
        assertEquals(1, res.seniorityYears)
        assertBs("0.00", res.seniorityPercentage)
        assertBs("0.00", res.seniorityBonus)
    }

    @Test
    fun `caso 2 trabajador con dos anos recibe 5 pct sobre 1 SMN general y 3 SMN productiva`() {
        val general = engine.calculate(
            worker(hireDate = NuvoraDate(2024, 1, 15), classification = CompanyClassification.GENERAL),
            entry(),
            rules2026
        )
        assertEquals(2, general.seniorityYears)
        assertBs("5.00", general.seniorityPercentage)
        assertBs("165.00", general.seniorityBonus) // 3300 * 5%

        val productiva = engine.calculate(
            worker(hireDate = NuvoraDate(2024, 1, 15), classification = CompanyClassification.PRODUCTIVA),
            entry(),
            rules2026
        )
        assertBs("495.00", productiva.seniorityBonus) // 9900 * 5%
    }

    @Test
    fun `caso 3 trabajador con seis anos recibe 11 pct`() {
        val res = engine.calculate(worker(hireDate = NuvoraDate(2020, 3, 1)), entry(), rules2026)
        assertEquals(6, res.seniorityYears)
        assertBs("11.00", res.seniorityPercentage)
        assertBs("363.00", res.seniorityBonus) // 3300 * 11%
    }

    @Test
    fun `caso 4 trabajador con ocho anos recibe 18 pct`() {
        val res = engine.calculate(worker(hireDate = NuvoraDate(2018, 1, 10)), entry(), rules2026)
        assertEquals(8, res.seniorityYears)
        assertBs("18.00", res.seniorityPercentage)
        assertBs("594.00", res.seniorityBonus) // 3300 * 18%
    }

    @Test
    fun `caso 5 trabajador con 25 anos recibe 50 pct`() {
        val res = engine.calculate(worker(hireDate = NuvoraDate(2001, 5, 1)), entry(), rules2026)
        assertEquals(25, res.seniorityYears)
        assertBs("50.00", res.seniorityPercentage)
        assertBs("1650.00", res.seniorityBonus) // 3300 * 50%
    }

    @Test
    fun `caso 6 trabajador con sueldo SMN Bs 3300`() {
        val res = engine.calculate(worker(basicSalary = BigDecimal("3300.00")), entry(), rules2026)
        assertBs("3300.00", res.totalGanado)
        assertBs("419.43", res.sipTotal) // 330.00 + 56.43 + 16.50 + 16.50
        assertBs("0.00", res.ansTotal)
        assertBs("0.00", res.rcIvaNetPayable)
        assertBs("2880.57", res.netPayable)
        assertBs("567.93", res.employerChargesTotal) // 330.00 + 56.43 + 66.00 + 115.50
        assertBs("275.00", res.aguinaldoProvision)
        assertBs("275.00", res.indemnizacionProvision)
        assertBs("3867.93", res.directEmployerCost)
        assertBs("4417.93", res.totalEmployerCost)
    }

    @Test
    fun `caso 7 trabajador con sueldo Bs 5000`() {
        val res = engine.calculate(worker(basicSalary = BigDecimal("5000.00")), entry(), rules2026)
        assertBs("5000.00", res.totalGanado)
        assertBs("635.50", res.sipTotal) // 500 + 85.50 + 25 + 25
        assertBs("0.00", res.ansTotal)
        assertBs("0.00", res.rcIvaNetPayable)
        assertBs("4364.50", res.netPayable)
        assertBs("860.50", res.employerChargesTotal) // 500 + 85.50 + 100 + 175
        assertBs("416.67", res.aguinaldoProvision)
        assertBs("416.67", res.indemnizacionProvision)
        assertBs("6693.84", res.totalEmployerCost)
    }

    @Test
    fun `casos 8 10 11 12 16 17 sueldo elevado Bs 40000 con SIP ANS RCIVA y costo empresa`() {
        val res = engine.calculate(
            worker(basicSalary = BigDecimal("40000.00")),
            entry(form110 = BigDecimal("1000.00")),
            rules2026
        )
        assertBs("40000.00", res.totalGanado)
        // SIP 12.71%: 4000 + 684 + 200 + 200 = 5084.00
        assertBs("5084.00", res.sipTotal)
        // ANS: (40000-13000)*1.15% + (40000-25000)*5.74% + (40000-35000)*11.48%
        // = 27000*0.0115 (310.50) + 15000*0.0574 (861.00) + 5000*0.1148 (574.00) = 1745.50
        assertBs("1745.50", res.ansTotal)
        // Sueldo neto = 40000 - 5084 - 1745.50 = 33170.50
        // Base RC-IVA = 33170.50 - 6600.00 = 26570.50
        // Impuesto 13% = 3454.17 (3454.165 HALF_UP)
        // Menos 1 SMN (429.00) = 3025.17
        // Menos Form 110 (1000.00) = 2025.17
        assertBs("26570.50", res.rcIvaBaseImponible)
        assertBs("3454.17", res.rcIvaImpuesto13)
        assertBs("2025.17", res.rcIvaNetPayable)
        assertBs("0.00", res.rcIvaNewCarryForwardBalance)
        // Liquido = 40000 - (5084 + 1745.50 + 2025.17) = 31145.33
        assertBs("31145.33", res.netPayable)
        // Cargas patronales 17.21% = 4000 + 684 + 800 + 1400 = 6884.00
        assertBs("6884.00", res.employerChargesTotal)
        // Provisiones = 3333.33 + 3333.33 = 6666.66
        assertBs("3333.33", res.aguinaldoProvision)
        assertBs("3333.33", res.indemnizacionProvision)
        assertBs("46884.00", res.directEmployerCost)
        assertBs("53550.66", res.totalEmployerCost)
    }

    @Test
    fun `caso 9 horas extras diurnas Art 55 LGT y modalidades especiales pendientes`() {
        val res = engine.calculate(
            worker(basicSalary = BigDecimal("4800.00")),
            entry(overtimeDayHours = BigDecimal("10"), nightHours = BigDecimal("4")),
            rules2026
        )
        // 4800 / 30 / 8 = 20/h; extra = 40/h; 10h = 400.00
        assertBs("400.00", res.overtimeDayAmount)
        assertBs("5200.00", res.totalGanado)
        // Night hours must be flagged as REQUIERE_REVISION and not invented
        assertTrue(res.hasPendingReviewItems)
        val nightLine = res.lines.first { it.code == "ING_HORAS_NOCTURNAS_PEND" }
        assertEquals(LegalValidationStatus.REQUIERE_REVISION, nightLine.validationStatus)
        assertBs("0.00", nightLine.amount)
    }

    @Test
    fun `casos 13 14 15 cargas patronales minero opcional y promedio 3 meses aguinaldo`() {
        val rulesWithMining = rules2026.copy(enableMiningExtraForMiningActivity = true)
        val res = engine.calculate(
            worker(
                basicSalary = BigDecimal("6000.00"),
                activity = EconomicActivity.MINERIA_METALURGIA,
                type = WorkerType.EMPLEADO
            ),
            entry(avg3m = BigDecimal("7200.00")),
            rulesWithMining
        )
        // Patronal 17.21% + 2.00% minero = 19.21% of 6000 = 1152.60
        assertBs("120.00", res.employerMiningExtra)
        assertBs("1152.60", res.employerChargesTotal)
        // Aguinaldo usa promedio 3 meses: 7200 / 12 = 600.00
        assertBs("600.00", res.aguinaldoProvision)
        // Indemnización usa total ganado mes: 6000 / 12 = 500.00
        assertBs("500.00", res.indemnizacionProvision)
    }

    @Test
    fun `casos 21 22 validaciones rechazan valores negativos y campos vacios o cero`() {
        val invalidEmpty = Validators.validateWorker("", "", "2026-01-01", "0", emptySet())
        assertTrue(invalidEmpty is ValidationOutcome.Invalid)

        val invalidNegative = Validators.validateWorker("Ana", "12345", "2026-01-01", "-500", emptySet())
        assertTrue(invalidNegative is ValidationOutcome.Invalid)

        var threwNegative = false
        try {
            engine.calculate(
                worker(basicSalary = BigDecimal("3300.00")),
                entry(overtimeDayHours = BigDecimal("-2")),
                rules2026
            )
        } catch (_: IllegalArgumentException) {
            threwNegative = true
        }
        assertTrue(threwNegative)
    }

    @Test
    fun `caso 23 redondeo decimales y formato monetario boliviano`() {
        assertEquals("Bs 1.234,56", MoneyFormatter.formatBs(BigDecimal("1234.564")))
        assertEquals("Bs 1.234,57", MoneyFormatter.formatBs(BigDecimal("1234.565")))
        assertEquals("-Bs 250,00", MoneyFormatter.formatBs(BigDecimal("-250")))
        assertFalse(MoneyFormatter.formatBs(BigDecimal("3300")).contains(",00,"))
    }

    @Test
    fun `auditoria rechaza horas nocturnas y vacaciones negativas y advierte exceso de vacaciones`() {
        var threwNight = false
        try {
            engine.calculate(
                worker(basicSalary = BigDecimal("4000.00")),
                entry(nightHours = BigDecimal("-1")),
                rules2026
            )
        } catch (_: IllegalArgumentException) {
            threwNight = true
        }
        assertTrue(threwNight)

        var threwVac = false
        try {
            engine.calculate(
                worker(basicSalary = BigDecimal("4000.00")),
                MonthlyEntryInput(periodYear = 2026, periodMonth = 12, usedVacationDays = BigDecimal("-2")),
                rules2026
            )
        } catch (_: IllegalArgumentException) {
            threwVac = true
        }
        assertTrue(threwVac)

        val excessVac = engine.calculate(
            worker(hireDate = NuvoraDate(2024, 1, 1), basicSalary = BigDecimal("4000.00")),
            MonthlyEntryInput(periodYear = 2026, periodMonth = 12, usedVacationDays = BigDecimal("20")),
            rules2026
        )
        assertTrue(excessVac.validationWarnings.any { it.contains("superan el derecho anual") })
        assertBs("0.00", excessVac.vacationSummary.pendingDays)
    }
}
