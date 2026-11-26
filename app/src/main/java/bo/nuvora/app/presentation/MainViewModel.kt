package bo.nuvora.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.designsystem.ThemeMode
import bo.nuvora.app.core.security.PinKeystoreHelper
import bo.nuvora.app.data.backups.EncryptedBackupManager
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.ManagementConfigEntity
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.PayrollPeriodEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.data.entities.WorkerEntity
import bo.nuvora.app.data.exports.PdfReportGenerator
import bo.nuvora.app.data.exports.PeriodReportPayload
import bo.nuvora.app.data.exports.XlsxWorkbookWriter
import bo.nuvora.app.data.preferences.UserPreferencesRepository
import bo.nuvora.app.data.preferences.UserPreferencesState
import bo.nuvora.app.data.repositories.NuvoraRepository
import bo.nuvora.app.data.repositories.PeriodEntryWithWorker
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.PayrollCalculationResult
import bo.nuvora.app.domain.models.PayrollRuleConfig
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal

data class PeriodFinancialTotals(
    val workerCount: Int = 0,
    val totalGanado: BigDecimal = BigDecimal.ZERO,
    val totalLaborDeductions: BigDecimal = BigDecimal.ZERO,
    val netPayable: BigDecimal = BigDecimal.ZERO,
    val employerCharges: BigDecimal = BigDecimal.ZERO,
    val provisions: BigDecimal = BigDecimal.ZERO,
    val directEmployerCost: BigDecimal = BigDecimal.ZERO,
    val totalEmployerCost: BigDecimal = BigDecimal.ZERO,
    val hasPendingReview: Boolean = false
)

data class MainUiState(
    val isReady: Boolean = false,
    val startupError: String? = null,
    val preferences: UserPreferencesState = UserPreferencesState(),
    val isLocked: Boolean = false,
    val lockError: String? = null,
    val activeManagement: ManagementConfigEntity? = null,
    val allManagements: List<ManagementConfigEntity> = emptyList(),
    val workers: List<WorkerEntity> = emptyList(),
    val periods: List<PayrollPeriodEntity> = emptyList(),
    val selectedPeriod: PayrollPeriodEntity? = null,
    val selectedPeriodEntries: List<PeriodEntryWithWorker> = emptyList(),
    val selectedPeriodTotals: PeriodFinancialTotals = PeriodFinancialTotals(),
    val yearEntries: List<PayrollEntryEntity> = emptyList(),
    val activeRules: PayrollRuleConfig = BolivianLaborRules.defaultRuleConfig(2026),
    val ruleVersions: List<RuleVersionEntity> = emptyList(),
    val auditEvents: List<AuditEventEntity> = emptyList(),
    val feedbackMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: NuvoraRepository,
    private val prefsRepo: UserPreferencesRepository,
    private val backupManager: EncryptedBackupManager
) : ViewModel() {

    private val _isReady = MutableStateFlow(false)
    private val _startupError = MutableStateFlow<String?>(null)
    private val _isLocked = MutableStateFlow(false)
    private val _lockError = MutableStateFlow<String?>(null)
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    private var lastInteractionMillis: Long = System.currentTimeMillis()
    private var initialLockEvaluated = false

    private val selectedYearFlow = prefsRepo.preferencesFlow.map { it.selectedYear }.distinctUntilChanged()
    private val selectedPeriodKeyFlow = prefsRepo.preferencesFlow
        .map { it.selectedYear to it.selectedMonth }
        .distinctUntilChanged()

    private val managementFlow = selectedYearFlow.flatMapLatest { year ->
        repository.observeManagement(year)
    }

    private val periodsFlow = selectedYearFlow.flatMapLatest { year ->
        repository.observePeriods(year)
    }

    private val yearEntriesFlow = selectedYearFlow.flatMapLatest { year ->
        repository.observeEntriesByYear(year)
    }

    private val selectedPeriodFlow = combine(periodsFlow, selectedPeriodKeyFlow) { periods, (_, month) ->
        periods.firstOrNull { it.month == month }
    }

    private val selectedPeriodEntriesFlow = selectedPeriodFlow.flatMapLatest { period ->
        if (period == null) {
            MutableStateFlow(emptyList())
        } else {
            combine(
                repository.observeEntriesByPeriod(period.id),
                repository.observeWorkers()
            ) { entries, workers ->
                val workersById = workers.associateBy { it.id }
                entries.mapNotNull { entry ->
                    workersById[entry.workerId]?.let { worker -> PeriodEntryWithWorker(entry, worker) }
                }.sortedBy { it.worker.fullName.lowercase() }
            }
        }
    }

    private val baseDataFlow = combine(
        prefsRepo.preferencesFlow,
        managementFlow,
        repository.observeAllManagements(),
        repository.observeWorkers(),
        periodsFlow
    ) { prefs, activeMgmt, allMgmt, workers, periods ->
        BaseDataBundle(prefs, activeMgmt, allMgmt, workers, periods)
    }

    private val payrollDataFlow = combine(
        selectedPeriodFlow,
        selectedPeriodEntriesFlow,
        yearEntriesFlow,
        repository.observeActiveRuleSet(),
        repository.observeRuleVersions()
    ) { selectedPeriod, periodEntries, yearEntries, rules, ruleVersions ->
        PayrollDataBundle(selectedPeriod, periodEntries, yearEntries, rules, ruleVersions)
    }

    private val securityFlow = combine(
        _isReady,
        _startupError,
        _isLocked,
        _lockError,
        _feedbackMessage,
        repository.observeAuditEvents(120)
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        SecurityUiBundle(
            ready = values[0] as Boolean,
            startupError = values[1] as String?,
            locked = values[2] as Boolean,
            lockError = values[3] as String?,
            feedback = values[4] as String?,
            audits = values[5] as List<AuditEventEntity>
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        payrollDataFlow,
        securityFlow
    ) { base, payroll, sec ->
        val totals = computeTotals(payroll.periodEntries)
        MainUiState(
            isReady = sec.ready,
            startupError = sec.startupError,
            preferences = base.prefs,
            isLocked = sec.locked,
            lockError = sec.lockError,
            activeManagement = base.activeMgmt,
            allManagements = base.allMgmt,
            workers = base.workers,
            periods = base.periods,
            selectedPeriod = payroll.selectedPeriod,
            selectedPeriodEntries = payroll.periodEntries,
            selectedPeriodTotals = totals,
            yearEntries = payroll.yearEntries,
            activeRules = payroll.rules,
            ruleVersions = payroll.ruleVersions,
            auditEvents = sec.audits,
            feedbackMessage = sec.feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        initializeApp()
        startInactivityWatcher()
    }

    fun retryInitialization() {
        _isReady.value = false
        _startupError.value = null
        initializeApp()
    }

    private fun initializeApp() {
        viewModelScope.launch {
            runCatching {
                val prefs = prefsRepo.preferencesFlow.first()
                repository.ensureInitialized(prefs.selectedYear)
                prefs
            }.onSuccess { prefs ->
                _startupError.value = null
                if (!initialLockEvaluated) {
                    initialLockEvaluated = true
                    _isLocked.value = prefs.pinEnabled
                }
                _isReady.value = true
            }.onFailure { err ->
                _startupError.value = err.message ?: "No se pudo inicializar el almacenamiento local."
                _isReady.value = true
            }
        }
    }

    private fun startInactivityWatcher() {
        viewModelScope.launch {
            while (true) {
                delay(5_000)
                val prefs = uiState.value.preferences
                if (prefs.pinEnabled && prefs.inactivityTimeoutSeconds > 0 && !_isLocked.value) {
                    val elapsedSec = (System.currentTimeMillis() - lastInteractionMillis) / 1000L
                    if (elapsedSec >= prefs.inactivityTimeoutSeconds) {
                        _isLocked.value = true
                    }
                }
            }
        }
    }

    fun recordUserInteraction() {
        lastInteractionMillis = System.currentTimeMillis()
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun completeWelcome() {
        viewModelScope.launch {
            prefsRepo.setWelcomeCompleted()
        }
    }

    fun selectPeriod(year: Int, month: Int) {
        viewModelScope.launch {
            repository.ensureInitialized(year)
            prefsRepo.setSelectedPeriod(year, month)
        }
    }

    fun unlockWithPin(pin: String) {
        val prefs = uiState.value.preferences
        if (PinKeystoreHelper.verifyPin(pin, prefs.pinSaltBase64, prefs.pinSealedHash)) {
            _lockError.value = null
            _isLocked.value = false
            lastInteractionMillis = System.currentTimeMillis()
        } else {
            _lockError.value = "PIN incorrecto. Intente nuevamente."
        }
    }

    fun unlockWithBiometric() {
        _lockError.value = null
        _isLocked.value = false
        lastInteractionMillis = System.currentTimeMillis()
    }

    fun lockNow() {
        if (uiState.value.preferences.pinEnabled) {
            _isLocked.value = true
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun configurePin(pin: String) {
        viewModelScope.launch {
            if (pin.length < 4) {
                _feedbackMessage.value = "El PIN debe tener al menos 4 dígitos."
                return@launch
            }
            prefsRepo.configurePin(pin)
            _feedbackMessage.value = "PIN de seguridad activado y protegido con Android Keystore."
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            prefsRepo.disablePin()
            _isLocked.value = false
            _feedbackMessage.value = "Bloqueo por PIN desactivado."
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBiometricEnabled(enabled)
            _feedbackMessage.value = if (enabled) {
                "Autenticación biométrica habilitada."
            } else {
                "Autenticación biométrica deshabilitada."
            }
        }
    }

    fun setInactivityTimeout(seconds: Int) {
        viewModelScope.launch {
            prefsRepo.setInactivityTimeoutSeconds(seconds)
            _feedbackMessage.value = if (seconds == 0) {
                "Bloqueo por inactividad desactivado."
            } else {
                "Bloqueo automático configurado en $seconds segundos."
            }
        }
    }

    fun saveWorker(
        editingWorkerId: Long?,
        fullName: String,
        documentId: String,
        hireDateRaw: String,
        basicSalaryRaw: String,
        workerType: WorkerType,
        companyClassification: CompanyClassification,
        economicActivity: EconomicActivity,
        workShiftType: WorkShiftType,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveWorker(
                editingWorkerId = editingWorkerId,
                fullName = fullName,
                documentId = documentId,
                hireDateRaw = hireDateRaw,
                basicSalaryRaw = basicSalaryRaw,
                workerType = workerType,
                companyClassification = companyClassification,
                economicActivity = economicActivity,
                workShiftType = workShiftType
            ).onSuccess {
                _feedbackMessage.value = if (editingWorkerId == null) {
                    "Trabajador registrado correctamente."
                } else {
                    "Trabajador actualizado correctamente."
                }
                onSuccess()
            }.onFailure { err ->
                onError(err.message ?: "No se pudo guardar el trabajador.")
            }
        }
    }

    fun retireWorker(workerId: Long) {
        viewModelScope.launch {
            repository.retireWorkerLogically(workerId, NuvoraDate.today())
                .onSuccess { _feedbackMessage.value = "Trabajador retirado lógicamente. Sus planillas históricas se conservan." }
                .onFailure { _feedbackMessage.value = it.message ?: "Error al retirar trabajador." }
        }
    }

    fun reactivateWorker(workerId: Long) {
        viewModelScope.launch {
            repository.reactivateWorker(workerId)
                .onSuccess { _feedbackMessage.value = "Trabajador reactivado." }
                .onFailure { _feedbackMessage.value = it.message ?: "Error al reactivar trabajador." }
        }
    }

    suspend fun previewCalculation(worker: WorkerEntity, entryInput: MonthlyEntryInput): PayrollCalculationResult =
        repository.calculatePreview(worker, entryInput)

    suspend fun getWorkerById(workerId: Long): WorkerEntity? =
        repository.getWorkerById(workerId)

    suspend fun getEntryForPeriodAndWorker(periodId: Long, workerId: Long): PayrollEntryEntity? =
        repository.getEntryForPeriodAndWorker(periodId, workerId)

    suspend fun getEntryById(entryId: Long): PayrollEntryEntity? =
        repository.getEntryById(entryId)

    fun observeLinesForEntry(entryId: Long): Flow<List<PayrollLineEntity>> =
        repository.observeLinesForEntry(entryId)

    fun savePayrollEntry(
        year: Int,
        month: Int,
        workerId: Long,
        entryInput: MonthlyEntryInput,
        onSuccess: (Long) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.saveCalculatedPayrollEntry(year, month, workerId, entryInput)
                .onSuccess { entryId ->
                    _feedbackMessage.value = "Cálculo guardado en planilla ${BolivianMonths.nameOf(month)} $year."
                    onSuccess(entryId)
                }
                .onFailure { err ->
                    onError(err.message ?: "Error al guardar la planilla.")
                }
        }
    }

    fun deletePayrollEntry(entryId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEntryFromOpenPeriod(entryId)
                .onSuccess {
                    _feedbackMessage.value = "Registro eliminado de la planilla."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Error al eliminar registro." }
        }
    }

    fun closePeriod(year: Int, month: Int) {
        viewModelScope.launch {
            repository.closePeriod(year, month)
                .onSuccess { _feedbackMessage.value = "Período ${BolivianMonths.nameOf(month)} $year cerrado y protegido." }
                .onFailure { _feedbackMessage.value = it.message ?: "No se pudo cerrar el período." }
        }
    }

    fun reopenPeriod(year: Int, month: Int, reason: String) {
        viewModelScope.launch {
            repository.reopenPeriod(year, month, reason)
                .onSuccess { _feedbackMessage.value = "Período reabierto de forma controlada." }
                .onFailure { _feedbackMessage.value = it.message ?: "No se pudo reabrir el período." }
        }
    }

    fun calculateGeneralPayroll(year: Int, month: Int) {
        viewModelScope.launch {
            repository.calculateAllActiveWorkersForPeriod(year, month)
                .onSuccess { processedCount ->
                    _feedbackMessage.value = "Cálculo general completado: $processedCount trabajador(es) procesado(s) en ${BolivianMonths.nameOf(month)} $year."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.message ?: "No se pudo ejecutar el cálculo general."
                }
        }
    }

    fun updateCompanyAndYear(
        year: Int,
        companyName: String,
        classification: CompanyClassification,
        activity: EconomicActivity
    ) {
        viewModelScope.launch {
            repository.switchOrCreateManagementYear(year, companyName, classification, activity)
                .onSuccess {
                    prefsRepo.setSelectedPeriod(year, uiState.value.preferences.selectedMonth)
                    _feedbackMessage.value = "Configuración empresarial y gestión $year actualizadas."
                }
                .onFailure { _feedbackMessage.value = it.message ?: "Error al guardar configuración." }
        }
    }

    fun closeManagementYear(year: Int) {
        viewModelScope.launch {
            repository.closeManagementYear(year)
                .onSuccess { _feedbackMessage.value = "Gestión $year cerrada correctamente." }
                .onFailure { _feedbackMessage.value = it.message ?: "No se pudo cerrar la gestión." }
        }
    }

    fun updateRuleParameter(
        parameterCode: String,
        newValueRaw: String,
        normativeSource: String,
        normativeArticle: String,
        effectiveDate: String,
        enableMiningToggle: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateRuleParameter(
                parameterCode = parameterCode,
                newValueRaw = newValueRaw,
                normativeSource = normativeSource,
                normativeArticle = normativeArticle,
                effectiveDate = effectiveDate,
                enableMiningToggle = enableMiningToggle
            ).onSuccess { newVersion ->
                _feedbackMessage.value = "Parámetro actualizado (Reglas v$newVersion). Historial registrado."
            }.onFailure {
                _feedbackMessage.value = it.message ?: "Error al actualizar parámetro."
            }
        }
    }

    fun exportPeriodPdf(outputStream: OutputStream, year: Int, month: Int?) {
        viewModelScope.launch {
            runCatching {
                val payload = buildReportPayload(year, month)
                withContext(Dispatchers.IO) {
                    outputStream.use { PdfReportGenerator.writePeriodPdf(payload, it) }
                }
            }.onSuccess {
                _feedbackMessage.value = "Documento PDF generado y guardado correctamente."
            }.onFailure { err ->
                runCatching { withContext(Dispatchers.IO) { outputStream.close() } }
                _feedbackMessage.value = "Error al exportar PDF: ${err.message}"
            }
        }
    }

    fun exportPeriodXlsx(outputStream: OutputStream, year: Int, month: Int?) {
        viewModelScope.launch {
            runCatching {
                val payload = buildReportPayload(year, month)
                withContext(Dispatchers.IO) {
                    outputStream.use { XlsxWorkbookWriter.writePeriodWorkbook(payload, it) }
                }
            }.onSuccess {
                _feedbackMessage.value = "Libro Excel XLSX generado y guardado correctamente."
            }.onFailure { err ->
                runCatching { withContext(Dispatchers.IO) { outputStream.close() } }
                _feedbackMessage.value = "Error al exportar XLSX: ${err.message}"
            }
        }
    }

    suspend fun buildReportPayload(year: Int, month: Int?): PeriodReportPayload {
        val mgmt = uiState.value.activeManagement
        val companyName = mgmt?.companyName ?: "Mi Empresa Bolivia"
        val entries: List<PeriodEntryWithWorker>
        val statusLabel: String
        if (month != null) {
            entries = repository.getEntriesWithWorkersForPeriod(year, month)
            val p = repository.getPeriod(year, month)
            val statusEnum = PeriodStatus.entries.firstOrNull { it.name == p?.status } ?: PeriodStatus.SIN_REGISTRO
            statusLabel = statusEnum.label
        } else {
            val allWorkers = uiState.value.workers.associateBy { it.id }
            entries = uiState.value.yearEntries.mapNotNull { entry ->
                allWorkers[entry.workerId]?.let { w -> PeriodEntryWithWorker(entry, w) }
            }
            statusLabel = "Consolidado Anual"
        }

        val linesMap = mutableMapOf<Long, List<PayrollLineEntity>>()
        entries.forEach { item ->
            linesMap[item.entry.id] = repository.getLinesByEntryOnce(item.entry.id)
        }
        return PeriodReportPayload(
            companyName = companyName,
            managementYear = year,
            periodMonth = month,
            periodStatusLabel = statusLabel,
            entries = entries,
            linesByEntryId = linesMap
        )
    }

    fun exportEncryptedBackup(outputStream: OutputStream, password: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = backupManager.exportEncryptedBackup(password).getOrThrow()
                withContext(Dispatchers.IO) {
                    outputStream.use { it.write(bytes) }
                }
            }.onSuccess {
                _feedbackMessage.value = "Respaldo cifrado guardado correctamente."
            }.onFailure { err ->
                runCatching { withContext(Dispatchers.IO) { outputStream.close() } }
                _feedbackMessage.value = err.message ?: "Error al generar respaldo cifrado."
            }
        }
    }

    fun restoreEncryptedBackup(inputStream: InputStream, password: String) {
        viewModelScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) { inputStream.use { it.readBytes() } }
                val count = backupManager.restoreEncryptedBackup(bytes, password).getOrThrow()
                val restoredYear = repository.getActiveManagementYear()
                if (restoredYear != null) {
                    prefsRepo.setSelectedPeriod(restoredYear, 1)
                }
                count
            }.onSuccess { count ->
                _feedbackMessage.value = "Respaldo restaurado correctamente ($count registros)."
            }.onFailure { err ->
                _feedbackMessage.value = err.message ?: "No se pudo restaurar el respaldo."
            }
        }
    }

    private fun computeTotals(entries: List<PeriodEntryWithWorker>): PeriodFinancialTotals {
        if (entries.isEmpty()) return PeriodFinancialTotals()
        return PeriodFinancialTotals(
            workerCount = entries.size,
            totalGanado = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalGanado)) },
            totalLaborDeductions = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalLaborDeductions)) },
            netPayable = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.netPayable)) },
            employerCharges = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.employerChargesTotal)) },
            provisions = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.provisionsTotal)) },
            directEmployerCost = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.directEmployerCost)) },
            totalEmployerCost = entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalEmployerCost)) },
            hasPendingReview = entries.any { it.entry.hasPendingReview }
        )
    }

    private data class BaseDataBundle(
        val prefs: UserPreferencesState,
        val activeMgmt: ManagementConfigEntity?,
        val allMgmt: List<ManagementConfigEntity>,
        val workers: List<WorkerEntity>,
        val periods: List<PayrollPeriodEntity>
    )

    private data class PayrollDataBundle(
        val selectedPeriod: PayrollPeriodEntity?,
        val periodEntries: List<PeriodEntryWithWorker>,
        val yearEntries: List<PayrollEntryEntity>,
        val rules: PayrollRuleConfig,
        val ruleVersions: List<RuleVersionEntity>
    )

    private data class SecurityUiBundle(
        val ready: Boolean,
        val startupError: String?,
        val locked: Boolean,
        val lockError: String?,
        val feedback: String?,
        val audits: List<AuditEventEntity>
    )

    class Factory(
        private val repository: NuvoraRepository,
        private val prefsRepo: UserPreferencesRepository,
        private val backupManager: EncryptedBackupManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository, prefsRepo, backupManager) as T
        }
    }
}
