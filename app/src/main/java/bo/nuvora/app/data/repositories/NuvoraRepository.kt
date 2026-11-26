package bo.nuvora.app.data.repositories

import androidx.room.withTransaction
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.core.validation.ValidationOutcome
import bo.nuvora.app.core.validation.Validators
import bo.nuvora.app.data.database.NuvoraDatabase
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.CalculationSnapshotEntity
import bo.nuvora.app.data.entities.ManagementConfigEntity
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.PayrollPeriodEntity
import bo.nuvora.app.data.entities.RuleSetEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.data.entities.WorkerEntity
import bo.nuvora.app.domain.engine.NuvoraPayrollEngine
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.PayrollCalculationResult
import bo.nuvora.app.domain.models.PayrollRuleConfig
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerInput
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

data class PeriodEntryWithWorker(
    val entry: PayrollEntryEntity,
    val worker: WorkerEntity
)

class NuvoraRepository(
    private val db: NuvoraDatabase,
    private val engine: NuvoraPayrollEngine = NuvoraPayrollEngine()
) {

    fun observeAllManagements(): Flow<List<ManagementConfigEntity>> =
        db.managementConfigDao().observeAll()

    fun observeManagement(year: Int): Flow<ManagementConfigEntity?> =
        db.managementConfigDao().observeByYear(year)

    fun observeWorkers(): Flow<List<WorkerEntity>> =
        db.workerDao().observeAll()

    fun observeActiveWorkers(): Flow<List<WorkerEntity>> =
        db.workerDao().observeActive()

    fun observePeriods(year: Int): Flow<List<PayrollPeriodEntity>> =
        db.payrollPeriodDao().observeByYear(year)

    fun observeEntriesByYear(year: Int): Flow<List<PayrollEntryEntity>> =
        db.payrollEntryDao().observeByYear(year)

    fun observeEntriesByPeriod(periodId: Long): Flow<List<PayrollEntryEntity>> =
        db.payrollEntryDao().observeByPeriod(periodId)

    fun observeLinesForEntry(entryId: Long): Flow<List<PayrollLineEntity>> =
        db.payrollLineDao().observeByEntry(entryId)

    fun observeActiveRuleSet(): Flow<PayrollRuleConfig> =
        db.ruleSetDao().observeActive().map { entity ->
            entity?.toDomain() ?: BolivianLaborRules.defaultRuleConfig(2026)
        }

    fun observeRuleVersions(): Flow<List<RuleVersionEntity>> =
        db.ruleVersionDao().observeAll()

    fun observeAuditEvents(limit: Int = 100): Flow<List<AuditEventEntity>> =
        db.auditEventDao().observeRecent(limit)

    suspend fun ensureInitialized(defaultYear: Int = 2026) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            if (db.managementConfigDao().getByYear(defaultYear) == null) {
                db.managementConfigDao().upsert(
                    ManagementConfigEntity(
                        year = defaultYear,
                        companyName = "Mi Empresa Bolivia",
                        companyClassification = CompanyClassification.GENERAL.name,
                        economicActivity = EconomicActivity.COMERCIO_SERVICIOS.name,
                        isActive = true,
                        isClosed = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            ensureTwelvePeriodsForYear(defaultYear, now)

            if (db.ruleSetDao().getActiveOnce() == null) {
                val defaults = BolivianLaborRules.defaultRuleConfig(defaultYear)
                val ruleSetId = db.ruleSetDao().upsert(
                    RuleSetEntity(
                        code = "BO_GENERAL_2026",
                        name = "Normativa Laboral Bolivia 2026",
                        description = "Parámetros base vigentes (R.M. 088/26, D.S. 21060, Ley 065, Ley 1582, SIN RC-IVA).",
                        currentVersion = 1,
                        smnAmount = defaults.smnAmount.toPlainString(),
                        sipCotizacionPct = defaults.sipCotizacionPct.toPlainString(),
                        sipRiesgoComunPct = defaults.sipRiesgoComunPct.toPlainString(),
                        sipSolidarioAseguradoPct = defaults.sipSolidarioAseguradoPct.toPlainString(),
                        sipComisionPct = defaults.sipComisionPct.toPlainString(),
                        ansBracket1Threshold = defaults.ansBracket1Threshold.toPlainString(),
                        ansBracket1Pct = defaults.ansBracket1Pct.toPlainString(),
                        ansBracket2Threshold = defaults.ansBracket2Threshold.toPlainString(),
                        ansBracket2Pct = defaults.ansBracket2Pct.toPlainString(),
                        ansBracket3Threshold = defaults.ansBracket3Threshold.toPlainString(),
                        ansBracket3Pct = defaults.ansBracket3Pct.toPlainString(),
                        rcIvaRatePct = defaults.rcIvaRatePct.toPlainString(),
                        rcIvaMinNonTaxableSmnCount = defaults.rcIvaMinNonTaxableSmnCount,
                        rcIvaTaxCreditSmnCount = defaults.rcIvaTaxCreditSmnCount,
                        employerCnsPct = defaults.employerCnsPct.toPlainString(),
                        employerRiesgoProfesionalPct = defaults.employerRiesgoProfesionalPct.toPlainString(),
                        employerProviviendaPct = defaults.employerProviviendaPct.toPlainString(),
                        employerSolidarioPatronalPct = defaults.employerSolidarioPatronalPct.toPlainString(),
                        employerMiningExtraPct = defaults.employerMiningExtraPct.toPlainString(),
                        enableMiningExtraForMiningActivity = defaults.enableMiningExtraForMiningActivity,
                        overtimeDayMultiplier = defaults.overtimeDayMultiplier.toPlainString(),
                        overtimeMonthlyReferenceLimitHours = defaults.overtimeMonthlyReferenceLimitHours.toPlainString(),
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                defaults.parametersMetadata.forEach { param ->
                    db.ruleVersionDao().insert(
                        RuleVersionEntity(
                            ruleSetId = ruleSetId,
                            version = 1,
                            parameterCode = param.code,
                            parameterName = param.name,
                            previousValue = null,
                            newValue = if (param.isMonetaryValue) {
                                MoneyFormatter.formatBs(param.percentageOrValue)
                            } else {
                                "${MoneyFormatter.formatDecimal(param.percentageOrValue)}%"
                            },
                            normativeSource = param.source,
                            normativeArticle = "${param.norm} — ${param.article}",
                            publicationDate = param.publicationDate,
                            effectiveDate = param.effectiveDate,
                            taxBaseDescription = param.taxBaseDescription,
                            applicationConditions = param.applicationConditions,
                            validationStatus = param.validationStatus.name,
                            changedBy = "Sistema inicial Nuvora",
                            changedAt = now
                        )
                    )
                }
                db.auditEventDao().insert(
                    AuditEventEntity(
                        timestamp = now,
                        eventType = "SYSTEM_INIT",
                        entityType = "ManagementConfig",
                        entityId = defaultYear.toLong(),
                        summary = "Gestión $defaultYear inicializada",
                        details = "Se configuraron 12 períodos mensuales y parámetros normativos iniciales (SMN Bs 3.300,00).",
                        actor = "Sistema"
                    )
                )
            }
        }
    }

    private suspend fun ensureTwelvePeriodsForYear(year: Int, timestamp: Long) {
        for (month in 1..12) {
            if (db.payrollPeriodDao().getByYearAndMonth(year, month) == null) {
                db.payrollPeriodDao().insert(
                    PayrollPeriodEntity(
                        managementYear = year,
                        month = month,
                        status = PeriodStatus.SIN_REGISTRO.name,
                        closedAt = null,
                        reopenReason = null,
                        updatedAt = timestamp
                    )
                )
            }
        }
    }

    suspend fun switchOrCreateManagementYear(
        newYear: Int,
        companyName: String,
        classification: CompanyClassification,
        activity: EconomicActivity
    ): Result<Unit> = runCatching {
        require(newYear in 2020..2100) { "Gestión inválida: $newYear" }
        require(companyName.isNotBlank()) { "El nombre de la empresa es obligatorio." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val existing = db.managementConfigDao().getByYear(newYear)
            if (existing == null) {
                db.managementConfigDao().upsert(
                    ManagementConfigEntity(
                        year = newYear,
                        companyName = companyName.trim(),
                        companyClassification = classification.name,
                        economicActivity = activity.name,
                        isActive = true,
                        isClosed = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            } else {
                db.managementConfigDao().upsert(
                    existing.copy(
                        companyName = companyName.trim(),
                        companyClassification = classification.name,
                        economicActivity = activity.name,
                        isActive = true,
                        updatedAt = now
                    )
                )
            }
            db.managementConfigDao().setActiveYear(newYear)
            ensureTwelvePeriodsForYear(newYear, now)
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "MANAGEMENT_UPDATED",
                    entityType = "ManagementConfig",
                    entityId = newYear.toLong(),
                    summary = "Gestión $newYear activa (${companyName.trim()})",
                    details = "Clasificación: ${classification.label}, Actividad: ${activity.label}",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun closeManagementYear(year: Int): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val config = db.managementConfigDao().getByYear(year)
                ?: error("No existe la gestión $year")
            db.managementConfigDao().upsert(config.copy(isClosed = true, updatedAt = now))
            val periods = db.payrollPeriodDao().getAllOnce().filter { it.managementYear == year }
            periods.filter { it.status == PeriodStatus.CALCULADO.name }.forEach { period ->
                db.payrollPeriodDao().update(period.copy(status = PeriodStatus.CERRADO.name, closedAt = now, updatedAt = now))
            }
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "MANAGEMENT_CLOSED",
                    entityType = "ManagementConfig",
                    entityId = year.toLong(),
                    summary = "Gestión $year cerrada",
                    details = "Los períodos calculados de la gestión $year fueron protegidos.",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun saveWorker(
        editingWorkerId: Long?,
        fullName: String,
        documentId: String,
        hireDateRaw: String,
        basicSalaryRaw: String,
        workerType: WorkerType,
        companyClassification: CompanyClassification,
        economicActivity: EconomicActivity,
        workShiftType: WorkShiftType
    ): Result<Long> = runCatching {
        val existingWorkers = db.workerDao().getAllOnce()
        val otherDocs = existingWorkers
            .filter { it.id != editingWorkerId }
            .map { it.documentId }
            .toSet()

        when (val validation = Validators.validateWorker(fullName, documentId, hireDateRaw, basicSalaryRaw, otherDocs)) {
            is ValidationOutcome.Invalid -> throw IllegalArgumentException(validation.errors.first())
            ValidationOutcome.Valid -> Unit
        }

        val parsedDate = NuvoraDate.parseFlexibleOrNull(hireDateRaw)!!
        val parsedSalary = MoneyFormatter.round2(MoneyFormatter.parseInput(basicSalaryRaw)!!)
        val now = System.currentTimeMillis()

        db.withTransaction {
            if (editingWorkerId == null) {
                val id = db.workerDao().insert(
                    WorkerEntity(
                        fullName = fullName.trim(),
                        documentId = documentId.trim().uppercase(),
                        hireDateIso = parsedDate.toIsoString(),
                        basicSalary = parsedSalary.toPlainString(),
                        workerType = workerType.name,
                        companyClassification = companyClassification.name,
                        economicActivity = economicActivity.name,
                        workShiftType = workShiftType.name,
                        status = WorkerStatus.ACTIVO.name,
                        retirementDateIso = null,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                db.auditEventDao().insert(
                    AuditEventEntity(
                        timestamp = now,
                        eventType = "WORKER_CREATED",
                        entityType = "Worker",
                        entityId = id,
                        summary = "Trabajador registrado: ${fullName.trim()}",
                        details = "CI: ${documentId.trim().uppercase()} | Haber básico: ${MoneyFormatter.formatBs(parsedSalary)}",
                        actor = "Usuario"
                    )
                )
                id
            } else {
                val existing = db.workerDao().getById(editingWorkerId)
                    ?: error("Trabajador no encontrado.")
                db.workerDao().update(
                    existing.copy(
                        fullName = fullName.trim(),
                        documentId = documentId.trim().uppercase(),
                        hireDateIso = parsedDate.toIsoString(),
                        basicSalary = parsedSalary.toPlainString(),
                        workerType = workerType.name,
                        companyClassification = companyClassification.name,
                        economicActivity = economicActivity.name,
                        workShiftType = workShiftType.name,
                        updatedAt = now
                    )
                )
                db.auditEventDao().insert(
                    AuditEventEntity(
                        timestamp = now,
                        eventType = "WORKER_UPDATED",
                        entityType = "Worker",
                        entityId = editingWorkerId,
                        summary = "Datos actualizados: ${fullName.trim()}",
                        details = "CI: ${documentId.trim().uppercase()} | Haber básico: ${MoneyFormatter.formatBs(parsedSalary)}",
                        actor = "Usuario"
                    )
                )
                editingWorkerId
            }
        }
    }

    suspend fun retireWorkerLogically(workerId: Long, retirementDate: NuvoraDate = NuvoraDate.today()): Result<Unit> =
        runCatching {
            val now = System.currentTimeMillis()
            db.withTransaction {
                val worker = db.workerDao().getById(workerId) ?: error("Trabajador no encontrado.")
                db.workerDao().update(
                    worker.copy(
                        status = WorkerStatus.RETIRADO.name,
                        retirementDateIso = retirementDate.toIsoString(),
                        updatedAt = now
                    )
                )
                val historyCount = db.workerDao().countPayrollEntriesForWorker(workerId)
                db.auditEventDao().insert(
                    AuditEventEntity(
                        timestamp = now,
                        eventType = "WORKER_RETIRED",
                        entityType = "Worker",
                        entityId = workerId,
                        summary = "Retiro lógico: ${worker.fullName}",
                        details = "Fecha retiro: ${retirementDate.toDisplayString()}. Registros históricos preservados: $historyCount.",
                        actor = "Usuario"
                    )
                )
            }
        }

    suspend fun reactivateWorker(workerId: Long): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val worker = db.workerDao().getById(workerId) ?: error("Trabajador no encontrado.")
            db.workerDao().update(
                worker.copy(
                    status = WorkerStatus.ACTIVO.name,
                    retirementDateIso = null,
                    updatedAt = now
                )
            )
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "WORKER_REACTIVATED",
                    entityType = "Worker",
                    entityId = workerId,
                    summary = "Trabajador reactivado: ${worker.fullName}",
                    details = "Estado laboral restablecido a Activo.",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun getWorkerById(workerId: Long): WorkerEntity? = db.workerDao().getById(workerId)

    suspend fun getActiveRuleConfig(): PayrollRuleConfig =
        db.ruleSetDao().getActiveOnce()?.toDomain() ?: BolivianLaborRules.defaultRuleConfig(2026)

    suspend fun getPeriod(year: Int, month: Int): PayrollPeriodEntity? =
        db.payrollPeriodDao().getByYearAndMonth(year, month)

    suspend fun getEntryForPeriodAndWorker(periodId: Long, workerId: Long): PayrollEntryEntity? =
        db.payrollEntryDao().getByPeriodAndWorker(periodId, workerId)

    suspend fun getEntryById(entryId: Long): PayrollEntryEntity? =
        db.payrollEntryDao().getById(entryId)

    suspend fun getLinesByEntryOnce(entryId: Long): List<PayrollLineEntity> =
        db.payrollLineDao().getByEntryOnce(entryId)

    suspend fun getEntriesWithWorkersForPeriod(year: Int, month: Int): List<PeriodEntryWithWorker> {
        val period = db.payrollPeriodDao().getByYearAndMonth(year, month) ?: return emptyList()
        val entries = db.payrollEntryDao().getByPeriodOnce(period.id)
        val workersById = db.workerDao().getAllOnce().associateBy { it.id }
        return entries.mapNotNull { entry ->
            workersById[entry.workerId]?.let { worker -> PeriodEntryWithWorker(entry, worker) }
        }.sortedBy { it.worker.fullName.lowercase() }
    }

    suspend fun getActiveManagementYear(): Int? =
        db.managementConfigDao().getAllOnce().firstOrNull { it.isActive }?.year

    suspend fun calculatePreview(worker: WorkerEntity, entryInput: MonthlyEntryInput): PayrollCalculationResult {
        val rules = getActiveRuleConfig()
        return engine.calculate(worker.toDomain(), entryInput, rules)
    }

    suspend fun calculateAllActiveWorkersForPeriod(year: Int, month: Int): Result<Int> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val period = db.payrollPeriodDao().getByYearAndMonth(year, month)
                ?: error("Período ${BolivianMonths.nameOf(month)} $year no encontrado.")
            if (period.status == PeriodStatus.CERRADO.name) {
                error("El período ${BolivianMonths.nameOf(month)} $year está cerrado. Requiere reapertura controlada.")
            }

            val activeWorkers = db.workerDao().getAllOnce().filter { it.status == WorkerStatus.ACTIVO.name }
            if (activeWorkers.isEmpty()) {
                error("No existen trabajadores activos registrados para procesar.")
            }

            val existingWorkerIds = db.payrollEntryDao().getByPeriodOnce(period.id)
                .map { it.workerId }
                .toSet()
            val pendingWorkers = activeWorkers.filter { it.id !in existingWorkerIds }
            if (pendingWorkers.isEmpty()) {
                error("Todos los trabajadores activos ya tienen planilla registrada en ${BolivianMonths.nameOf(month)} $year.")
            }

            val rules = db.ruleSetDao().getActiveOnce()?.toDomain() ?: BolivianLaborRules.defaultRuleConfig(year)
            pendingWorkers.forEach { workerEntity ->
                val defaultInput = MonthlyEntryInput(periodYear = year, periodMonth = month)
                persistWorkerEntryInTx(
                    period = period,
                    workerEntity = workerEntity,
                    entryInput = defaultInput,
                    rules = rules,
                    now = now
                )
            }

            val allEntries = db.payrollEntryDao().getByPeriodOnce(period.id)
            val nextStatus = if (allEntries.any { it.hasPendingReview }) {
                PeriodStatus.PENDIENTE
            } else {
                PeriodStatus.CALCULADO
            }
            db.payrollPeriodDao().update(period.copy(status = nextStatus.name, updatedAt = now))
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "PAYROLL_BATCH_CALCULATED",
                    entityType = "PayrollPeriod",
                    entityId = period.id,
                    summary = "Cálculo general ${BolivianMonths.nameOf(month)} $year (${pendingWorkers.size} trab.)",
                    details = "Procesamiento masivo de trabajadores activos pendientes con reglas v${rules.version}.",
                    actor = "Usuario"
                )
            )
            pendingWorkers.size
        }
    }

    suspend fun saveCalculatedPayrollEntry(
        year: Int,
        month: Int,
        workerId: Long,
        entryInput: MonthlyEntryInput
    ): Result<Long> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val period = db.payrollPeriodDao().getByYearAndMonth(year, month)
                ?: error("Período ${BolivianMonths.nameOf(month)} $year no encontrado.")
            if (period.status == PeriodStatus.CERRADO.name) {
                error("El período ${BolivianMonths.nameOf(month)} $year está cerrado. Requiere reapertura controlada para modificarse.")
            }

            val workerEntity = db.workerDao().getById(workerId)
                ?: error("Trabajador no encontrado.")
            val rules = db.ruleSetDao().getActiveOnce()?.toDomain() ?: BolivianLaborRules.defaultRuleConfig(year)
            val (savedEntryId, result, wasNew) = persistWorkerEntryInTx(
                period = period,
                workerEntity = workerEntity,
                entryInput = entryInput,
                rules = rules,
                now = now
            )

            // Update period status
            val periodEntries = db.payrollEntryDao().getByPeriodOnce(period.id)
            val anyPending = periodEntries.any { it.hasPendingReview }
            val nextPeriodStatus = if (anyPending) PeriodStatus.PENDIENTE else PeriodStatus.CALCULADO
            db.payrollPeriodDao().update(period.copy(status = nextPeriodStatus.name, updatedAt = now))

            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = if (wasNew) "PAYROLL_ENTRY_CREATED" else "PAYROLL_ENTRY_UPDATED",
                    entityType = "PayrollEntry",
                    entityId = savedEntryId,
                    summary = "Planilla ${BolivianMonths.nameOf(month)} $year — ${workerEntity.fullName}",
                    details = "Total ganado: ${MoneyFormatter.formatBs(result.totalGanado)} | Líquido pagable: ${MoneyFormatter.formatBs(result.netPayable)} | Versión reglas v${result.ruleVersionUsed}",
                    actor = "Usuario"
                )
            )

            savedEntryId
        }
    }

    private suspend fun persistWorkerEntryInTx(
        period: PayrollPeriodEntity,
        workerEntity: WorkerEntity,
        entryInput: MonthlyEntryInput,
        rules: PayrollRuleConfig,
        now: Long
    ): Triple<Long, PayrollCalculationResult, Boolean> {
        val result = engine.calculate(workerEntity.toDomain(), entryInput, rules)
        val existingEntry = db.payrollEntryDao().getByPeriodAndWorker(period.id, workerEntity.id)
        val entryEntity = PayrollEntryEntity(
            id = existingEntry?.id ?: 0L,
            periodId = period.id,
            workerId = workerEntity.id,
            workedDays = entryInput.workedDays,
            unpaidAbsenceDays = entryInput.unpaidAbsenceDays,
            overtimeDayHours = entryInput.overtimeDayHours.toPlainString(),
            nightHours = entryInput.nightHours.toPlainString(),
            holidayHours = entryInput.holidayHours.toPlainString(),
            sundayHours = entryInput.sundayHours.toPlainString(),
            otherTaxableIncome = entryInput.otherTaxableIncome.toPlainString(),
            allowancesViaticos = entryInput.allowancesViaticos.toPlainString(),
            advances = entryInput.advances.toPlainString(),
            authorizedDeductions = entryInput.authorizedDeductions.toPlainString(),
            rcIvaForm110TaxCredit = entryInput.rcIvaForm110TaxCredit.toPlainString(),
            rcIvaPriorBalance = entryInput.rcIvaPriorBalance.toPlainString(),
            usedVacationDays = entryInput.usedVacationDays.toPlainString(),
            lastThreeMonthsAvgSalary = entryInput.lastThreeMonthsAvgSalary?.toPlainString(),
            earnedBasicSalary = result.earnedBasicSalary.toPlainString(),
            seniorityYears = result.seniorityYears,
            seniorityPercentage = result.seniorityPercentage.toPlainString(),
            seniorityBonus = result.seniorityBonus.toPlainString(),
            overtimeDayAmount = result.overtimeDayAmount.toPlainString(),
            totalGanado = result.totalGanado.toPlainString(),
            sipTotal = result.sipTotal.toPlainString(),
            ansTotal = result.ansTotal.toPlainString(),
            rcIvaNetPayable = result.rcIvaNetPayable.toPlainString(),
            rcIvaNewCarryForwardBalance = result.rcIvaNewCarryForwardBalance.toPlainString(),
            otherDeductionsTotal = result.otherDeductionsTotal.toPlainString(),
            totalLaborDeductions = result.totalLaborDeductions.toPlainString(),
            netPayable = result.netPayable.toPlainString(),
            employerChargesTotal = result.employerChargesTotal.toPlainString(),
            aguinaldoProvision = result.aguinaldoProvision.toPlainString(),
            indemnizacionProvision = result.indemnizacionProvision.toPlainString(),
            provisionsTotal = result.provisionsTotal.toPlainString(),
            directEmployerCost = result.directEmployerCost.toPlainString(),
            totalEmployerCost = result.totalEmployerCost.toPlainString(),
            vacationAnnualDays = result.vacationSummary.annualEntitlementDays,
            vacationPendingDays = result.vacationSummary.pendingDays.toPlainString(),
            hasPendingReview = result.hasPendingReviewItems,
            pendingReviewReasonsJson = JSONArray(result.pendingReviewReasons).toString(),
            validationWarningsJson = JSONArray(result.validationWarnings).toString(),
            ruleVersionUsed = result.ruleVersionUsed,
            createdAt = existingEntry?.createdAt ?: now,
            updatedAt = now
        )

        val savedEntryId = db.payrollEntryDao().upsert(entryEntity)
        db.payrollLineDao().deleteByEntry(savedEntryId)
        val lineEntities = result.lines.mapIndexed { index, line ->
            PayrollLineEntity(
                entryId = savedEntryId,
                code = line.code,
                category = line.category.name,
                name = line.name,
                taxableBase = line.taxableBase.toPlainString(),
                percentageOrRate = line.percentageOrRate,
                formulaDescription = line.formulaDescription,
                amount = line.amount.toPlainString(),
                normativeSource = line.normativeSource,
                normativeReference = line.normativeReference,
                validationStatus = line.validationStatus.name,
                calculationProcedure = line.calculationProcedure,
                sortOrder = index
            )
        }
        db.payrollLineDao().insertAll(lineEntities)

        val snapshotJson = buildCalculationSnapshotJson(workerEntity, entryInput, result, rules)
        db.calculationSnapshotDao().insert(
            CalculationSnapshotEntity(
                entryId = savedEntryId,
                periodId = period.id,
                workerId = workerEntity.id,
                ruleVersion = result.ruleVersionUsed,
                snapshotJson = snapshotJson,
                createdAt = now
            )
        )
        return Triple(savedEntryId, result, existingEntry == null)
    }

    suspend fun deleteEntryFromOpenPeriod(entryId: Long): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val entry = db.payrollEntryDao().getById(entryId) ?: error("Registro no encontrado.")
            val period = db.payrollPeriodDao().getById(entry.periodId) ?: error("Período no encontrado.")
            if (period.status == PeriodStatus.CERRADO.name) {
                error("No se puede eliminar un registro de un período cerrado.")
            }
            val worker = db.workerDao().getById(entry.workerId)
            db.payrollEntryDao().deleteById(entryId)
            val remaining = db.payrollEntryDao().getByPeriodOnce(period.id)
            val newStatus = when {
                remaining.isEmpty() -> PeriodStatus.SIN_REGISTRO
                remaining.any { it.hasPendingReview } -> PeriodStatus.PENDIENTE
                else -> PeriodStatus.CALCULADO
            }
            db.payrollPeriodDao().update(period.copy(status = newStatus.name, updatedAt = now))
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "PAYROLL_ENTRY_DELETED",
                    entityType = "PayrollEntry",
                    entityId = entryId,
                    summary = "Registro eliminado de ${BolivianMonths.nameOf(period.month)} ${period.managementYear}",
                    details = "Trabajador: ${worker?.fullName ?: entry.workerId}",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun closePeriod(year: Int, month: Int): Result<Unit> = runCatching {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val period = db.payrollPeriodDao().getByYearAndMonth(year, month)
                ?: error("Período no encontrado.")
            val entries = db.payrollEntryDao().getByPeriodOnce(period.id)
            if (entries.isEmpty()) {
                error("No se puede cerrar un período sin trabajadores procesados.")
            }
            if (entries.any { it.hasPendingReview }) {
                error("Existen conceptos pendientes de revisión normativa en este período. Resuélvalos antes de cerrar.")
            }
            db.payrollPeriodDao().update(
                period.copy(status = PeriodStatus.CERRADO.name, closedAt = now, updatedAt = now)
            )
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "PERIOD_CLOSED",
                    entityType = "PayrollPeriod",
                    entityId = period.id,
                    summary = "Período cerrado: ${BolivianMonths.nameOf(month)} $year",
                    details = "Planilla bloqueada con ${entries.size} trabajador(es) procesado(s).",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun reopenPeriod(year: Int, month: Int, reason: String): Result<Unit> = runCatching {
        require(reason.trim().length >= 6) {
            "Debe registrar un motivo de reapertura controlada (mínimo 6 caracteres)."
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val period = db.payrollPeriodDao().getByYearAndMonth(year, month)
                ?: error("Período no encontrado.")
            val entries = db.payrollEntryDao().getByPeriodOnce(period.id)
            val reopenedStatus = when {
                entries.isEmpty() -> PeriodStatus.SIN_REGISTRO
                entries.any { it.hasPendingReview } -> PeriodStatus.PENDIENTE
                else -> PeriodStatus.CALCULADO
            }
            db.payrollPeriodDao().update(
                period.copy(
                    status = reopenedStatus.name,
                    closedAt = null,
                    reopenReason = reason.trim(),
                    updatedAt = now
                )
            )
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "PERIOD_REOPENED",
                    entityType = "PayrollPeriod",
                    entityId = period.id,
                    summary = "Reapertura controlada: ${BolivianMonths.nameOf(month)} $year",
                    details = "Motivo: ${reason.trim()}",
                    actor = "Usuario"
                )
            )
        }
    }

    suspend fun updateRuleParameter(
        parameterCode: String,
        newValueRaw: String,
        normativeSource: String,
        normativeArticle: String,
        effectiveDate: String,
        enableMiningToggle: Boolean? = null
    ): Result<Int> = runCatching {
        require(normativeSource.isNotBlank()) { "La fuente normativa es obligatoria." }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val active = db.ruleSetDao().getActiveOnce() ?: error("No existe un conjunto de reglas activo.")
            val nextVersion = active.currentVersion + 1

            var prevDisplay = ""
            var newDisplay = ""
            var paramName = parameterCode
            var taxBaseDesc = ""
            var conditions = ""

            var updated = active.copy(currentVersion = nextVersion, updatedAt = now)

            if (enableMiningToggle != null && parameterCode == BolivianLaborRules.PARAM_PATRONAL_MINERO) {
                prevDisplay = if (active.enableMiningExtraForMiningActivity) "Habilitado (${active.employerMiningExtraPct}%)" else "No aplicable"
                newDisplay = if (enableMiningToggle) "Habilitado (${active.employerMiningExtraPct}%)" else "No aplicable"
                paramName = "Aporte Solidario Minero-Metalúrgico"
                taxBaseDesc = "Total Ganado en actividad Minería y Metalurgia"
                conditions = "Aplica únicamente a empleadores minero-metalúrgicos."
                updated = updated.copy(enableMiningExtraForMiningActivity = enableMiningToggle)
            } else {
                val parsed = MoneyFormatter.parseInput(newValueRaw)
                    ?: throw IllegalArgumentException("Valor numérico inválido.")
                require(parsed >= BigDecimal.ZERO) { "El parámetro no puede ser negativo." }
                val rounded = MoneyFormatter.round2(parsed)

                when (parameterCode) {
                    BolivianLaborRules.PARAM_SMN -> {
                        require(rounded > BigDecimal.ZERO) { "El SMN debe ser mayor a cero." }
                        prevDisplay = MoneyFormatter.formatBs(BigDecimal(active.smnAmount))
                        newDisplay = MoneyFormatter.formatBs(rounded)
                        paramName = "Salario Mínimo Nacional (SMN)"
                        taxBaseDesc = "Base bono antigüedad y mínimos RC-IVA"
                        conditions = "Vigente según disposición ministerial."
                        updated = updated.copy(smnAmount = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_SIP_COTIZACION -> {
                        Validators.validatePercentage(rounded, "Cotización SIP")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.sipCotizacionPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "SIP — Cotización mensual"
                        taxBaseDesc = "Total Ganado cotizable"
                        conditions = "Ley 065."
                        updated = updated.copy(sipCotizacionPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_SIP_RIESGO_COMUN -> {
                        Validators.validatePercentage(rounded, "Prima riesgo común SIP")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.sipRiesgoComunPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "SIP — Prima por riesgo común"
                        taxBaseDesc = "Total Ganado cotizable"
                        conditions = "Ley 065."
                        updated = updated.copy(sipRiesgoComunPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_SIP_SOLIDARIO -> {
                        Validators.validatePercentage(rounded, "Aporte solidario asegurado")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.sipSolidarioAseguradoPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "SIP — Aporte solidario asegurado"
                        taxBaseDesc = "Total Ganado cotizable"
                        conditions = "Ley 065."
                        updated = updated.copy(sipSolidarioAseguradoPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_SIP_COMISION -> {
                        Validators.validatePercentage(rounded, "Comisión Gestora")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.sipComisionPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "SIP — Comisión Gestora Pública"
                        taxBaseDesc = "Total Ganado cotizable"
                        conditions = "Ley 065."
                        updated = updated.copy(sipComisionPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_ANS_T1 -> {
                        Validators.validatePercentage(rounded, "ANS Tramo > 13.000")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.ansBracket1Pct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "ANS — Tramo > Bs 13.000"
                        taxBaseDesc = "Excedente sobre Bs 13.000"
                        conditions = "Ley 065 / Ley 1582."
                        updated = updated.copy(ansBracket1Pct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_ANS_T2 -> {
                        Validators.validatePercentage(rounded, "ANS Tramo > 25.000")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.ansBracket2Pct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "ANS — Tramo > Bs 25.000"
                        taxBaseDesc = "Excedente sobre Bs 25.000"
                        conditions = "Ley 065 / Ley 1582."
                        updated = updated.copy(ansBracket2Pct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_ANS_T3 -> {
                        Validators.validatePercentage(rounded, "ANS Tramo > 35.000")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.ansBracket3Pct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "ANS — Tramo > Bs 35.000"
                        taxBaseDesc = "Excedente sobre Bs 35.000"
                        conditions = "Ley 065 / Ley 1582."
                        updated = updated.copy(ansBracket3Pct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_PATRONAL_CNS -> {
                        Validators.validatePercentage(rounded, "Seguro Corto Plazo CNS")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.employerCnsPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "Carga patronal — Seguro Corto Plazo"
                        taxBaseDesc = "Total Ganado"
                        conditions = "Ente gestor de salud."
                        updated = updated.copy(employerCnsPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_PATRONAL_RIESGO -> {
                        Validators.validatePercentage(rounded, "Riesgo profesional")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.employerRiesgoProfesionalPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "Carga patronal — Riesgo profesional"
                        taxBaseDesc = "Total Ganado cotizable"
                        conditions = "Ley 065 Art. 84."
                        updated = updated.copy(employerRiesgoProfesionalPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_PATRONAL_PROVIVIENDA -> {
                        Validators.validatePercentage(rounded, "Provivienda")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.employerProviviendaPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "Carga patronal — Provivienda"
                        taxBaseDesc = "Total Ganado"
                        conditions = "D.S. 25958."
                        updated = updated.copy(employerProviviendaPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_PATRONAL_SOLIDARIO -> {
                        Validators.validatePercentage(rounded, "Aporte Patronal Solidario")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.employerSolidarioPatronalPct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "Carga patronal — Aporte Solidario"
                        taxBaseDesc = "Total Ganado"
                        conditions = "Ley 065 / Ley 1582."
                        updated = updated.copy(employerSolidarioPatronalPct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_RCIVA_TASA -> {
                        Validators.validatePercentage(rounded, "Alícuota RC-IVA")?.let { throw IllegalArgumentException(it) }
                        prevDisplay = "${active.rcIvaRatePct}%"
                        newDisplay = "${rounded.toPlainString()}%"
                        paramName = "RC-IVA — Alícuota tributaria"
                        taxBaseDesc = "Base imponible RC-IVA"
                        conditions = "Ley 843 / SIN."
                        updated = updated.copy(rcIvaRatePct = rounded.toPlainString())
                    }
                    BolivianLaborRules.PARAM_HORAS_EXTRAS_DIURNAS -> {
                        require(rounded >= BigDecimal.ONE && rounded <= BigDecimal("5.00")) {
                            "El multiplicador de horas extras diurnas debe estar entre 1,00 y 5,00 (LGT Art. 55 = 2,00)."
                        }
                        prevDisplay = "×${active.overtimeDayMultiplier}"
                        newDisplay = "×${rounded.toPlainString()}"
                        paramName = "Horas extras diurnas — Factor multiplicador"
                        taxBaseDesc = "Valor hora ordinaria = Haber Básico / 30 / 8"
                        conditions = "Art. 55 LGT establece factor 2,00 (recargo 100%)."
                        updated = updated.copy(overtimeDayMultiplier = rounded.toPlainString())
                    }
                    else -> throw IllegalArgumentException("Parámetro no editable directamente: $parameterCode")
                }
            }

            db.ruleSetDao().upsert(updated)
            db.ruleVersionDao().insert(
                RuleVersionEntity(
                    ruleSetId = active.id,
                    version = nextVersion,
                    parameterCode = parameterCode,
                    parameterName = paramName,
                    previousValue = prevDisplay,
                    newValue = newDisplay,
                    normativeSource = normativeSource.trim(),
                    normativeArticle = normativeArticle.trim().ifEmpty { "Actualización configurada" },
                    publicationDate = NuvoraDate.today().toIsoString(),
                    effectiveDate = effectiveDate.trim().ifEmpty { NuvoraDate.today().toIsoString() },
                    taxBaseDescription = taxBaseDesc,
                    applicationConditions = conditions,
                    validationStatus = LegalValidationStatus.VERIFICADO.name,
                    changedBy = "Administrador local",
                    changedAt = now
                )
            )
            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = now,
                    eventType = "RULE_PARAMETER_CHANGED",
                    entityType = "RuleVersion",
                    entityId = active.id,
                    summary = "Parámetro modificado: $paramName (v$nextVersion)",
                    details = "Anterior: $prevDisplay -> Nuevo: $newDisplay | Fuente: ${normativeSource.trim()}",
                    actor = "Administrador local"
                )
            )
            nextVersion
        }
    }

    private fun buildCalculationSnapshotJson(
        worker: WorkerEntity,
        entry: MonthlyEntryInput,
        result: PayrollCalculationResult,
        rules: PayrollRuleConfig
    ): String {
        val root = JSONObject()
        root.put("workerId", worker.id)
        root.put("workerName", worker.fullName)
        root.put("documentId", worker.documentId)
        root.put("periodYear", entry.periodYear)
        root.put("periodMonth", entry.periodMonth)
        root.put("ruleVersion", rules.version)
        root.put("smnAmount", rules.smnAmount.toPlainString())
        root.put("totalGanado", result.totalGanado.toPlainString())
        root.put("sipTotal", result.sipTotal.toPlainString())
        root.put("ansTotal", result.ansTotal.toPlainString())
        root.put("rcIvaNetPayable", result.rcIvaNetPayable.toPlainString())
        root.put("netPayable", result.netPayable.toPlainString())
        root.put("employerChargesTotal", result.employerChargesTotal.toPlainString())
        root.put("provisionsTotal", result.provisionsTotal.toPlainString())
        root.put("totalEmployerCost", result.totalEmployerCost.toPlainString())
        val linesArray = JSONArray()
        result.lines.forEach { line ->
            linesArray.put(
                JSONObject().apply {
                    put("code", line.code)
                    put("name", line.name)
                    put("amount", line.amount.toPlainString())
                    put("status", line.validationStatus.name)
                }
            )
        }
        root.put("lines", linesArray)
        return root.toString()
    }
}

fun WorkerEntity.toDomain(): WorkerInput = WorkerInput(
    id = id,
    fullName = fullName,
    documentId = documentId,
    hireDate = NuvoraDate.parseIsoOrNull(hireDateIso) ?: NuvoraDate.today(),
    basicSalary = BigDecimal(basicSalary),
    workerType = WorkerType.entries.firstOrNull { it.name == workerType } ?: WorkerType.EMPLEADO,
    companyClassification = CompanyClassification.entries.firstOrNull { it.name == companyClassification } ?: CompanyClassification.GENERAL,
    economicActivity = EconomicActivity.entries.firstOrNull { it.name == economicActivity } ?: EconomicActivity.COMERCIO_SERVICIOS,
    workShiftType = WorkShiftType.entries.firstOrNull { it.name == workShiftType } ?: WorkShiftType.DIURNA_ORDINARIA,
    status = WorkerStatus.entries.firstOrNull { it.name == status } ?: WorkerStatus.ACTIVO,
    retirementDate = retirementDateIso?.let { NuvoraDate.parseIsoOrNull(it) }
)

fun RuleSetEntity.toDomain(): PayrollRuleConfig {
    val cfg = PayrollRuleConfig(
        version = currentVersion,
        smnAmount = BigDecimal(smnAmount),
        sipCotizacionPct = BigDecimal(sipCotizacionPct),
        sipRiesgoComunPct = BigDecimal(sipRiesgoComunPct),
        sipSolidarioAseguradoPct = BigDecimal(sipSolidarioAseguradoPct),
        sipComisionPct = BigDecimal(sipComisionPct),
        ansBracket1Threshold = BigDecimal(ansBracket1Threshold),
        ansBracket1Pct = BigDecimal(ansBracket1Pct),
        ansBracket2Threshold = BigDecimal(ansBracket2Threshold),
        ansBracket2Pct = BigDecimal(ansBracket2Pct),
        ansBracket3Threshold = BigDecimal(ansBracket3Threshold),
        ansBracket3Pct = BigDecimal(ansBracket3Pct),
        rcIvaRatePct = BigDecimal(rcIvaRatePct),
        rcIvaMinNonTaxableSmnCount = rcIvaMinNonTaxableSmnCount,
        rcIvaTaxCreditSmnCount = rcIvaTaxCreditSmnCount,
        employerCnsPct = BigDecimal(employerCnsPct),
        employerRiesgoProfesionalPct = BigDecimal(employerRiesgoProfesionalPct),
        employerProviviendaPct = BigDecimal(employerProviviendaPct),
        employerSolidarioPatronalPct = BigDecimal(employerSolidarioPatronalPct),
        employerMiningExtraPct = BigDecimal(employerMiningExtraPct),
        enableMiningExtraForMiningActivity = enableMiningExtraForMiningActivity,
        overtimeDayMultiplier = BigDecimal(overtimeDayMultiplier),
        overtimeMonthlyReferenceLimitHours = BigDecimal(overtimeMonthlyReferenceLimitHours)
    )
    return cfg.copy(parametersMetadata = BolivianLaborRules.buildParameters(cfg))
}
