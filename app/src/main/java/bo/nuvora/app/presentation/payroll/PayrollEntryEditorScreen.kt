package bo.nuvora.app.presentation.payroll

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraMoneyCardStyle
import bo.nuvora.app.core.designsystem.NuvoraMoneyInlineStyle
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraTextField
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.SectionHeader
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.WorkerEntity
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.PayrollCalculationResult
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.presentation.MainUiState
import bo.nuvora.app.presentation.workers.EnumSelectorDropdown
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayrollEntryEditorScreen(
    uiState: MainUiState,
    initialWorkerId: Long?,
    onLoadExistingEntry: suspend (Long, Long) -> PayrollEntryEntity?,
    onPreviewCalculation: suspend (WorkerEntity, MonthlyEntryInput) -> PayrollCalculationResult,
    onSaveEntry: (Int, Int, Long, MonthlyEntryInput, (Long) -> Unit, (String) -> Unit) -> Unit,
    onGoToWorkers: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = NuvoraThemeTokens.colors
    val year = uiState.preferences.selectedYear
    val month = uiState.preferences.selectedMonth
    val isPeriodClosed = uiState.selectedPeriod?.status == PeriodStatus.CERRADO.name
    val activeWorkers = remember(uiState.workers) {
        uiState.workers.filter { it.status == WorkerStatus.ACTIVO.name }
    }

    var selectedWorker by remember(activeWorkers, initialWorkerId) {
        mutableStateOf(
            activeWorkers.firstOrNull { it.id == initialWorkerId } ?: activeWorkers.firstOrNull()
        )
    }

    var workedDaysStr by remember { mutableStateOf("30") }
    var unpaidAbsenceStr by remember { mutableStateOf("0") }
    var overtimeDayStr by remember { mutableStateOf("0") }
    var nightHoursStr by remember { mutableStateOf("0") }
    var holidayHoursStr by remember { mutableStateOf("0") }
    var sundayHoursStr by remember { mutableStateOf("0") }
    var otherIncomeStr by remember { mutableStateOf("0") }
    var viaticosStr by remember { mutableStateOf("0") }
    var advancesStr by remember { mutableStateOf("0") }
    var authDeductionsStr by remember { mutableStateOf("0") }
    var rcIvaForm110Str by remember { mutableStateOf("0") }
    var rcIvaPriorStr by remember { mutableStateOf("0") }
    var usedVacationsStr by remember { mutableStateOf("0") }
    var avg3MonthsStr by remember { mutableStateOf("") }

    var previewResult by remember { mutableStateOf<PayrollCalculationResult?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    // Load existing entry if editing worker in this period, or reset to clean defaults
    LaunchedEffect(selectedWorker?.id, uiState.selectedPeriod?.id) {
        val w = selectedWorker
        val periodId = uiState.selectedPeriod?.id
        val existing = if (w != null && periodId != null) {
            onLoadExistingEntry(periodId, w.id)
        } else {
            null
        }
        if (existing != null) {
            workedDaysStr = existing.workedDays.toString()
            unpaidAbsenceStr = existing.unpaidAbsenceDays.toString()
            overtimeDayStr = existing.overtimeDayHours
            nightHoursStr = existing.nightHours
            holidayHoursStr = existing.holidayHours
            sundayHoursStr = existing.sundayHours
            otherIncomeStr = existing.otherTaxableIncome
            viaticosStr = existing.allowancesViaticos
            advancesStr = existing.advances
            authDeductionsStr = existing.authorizedDeductions
            rcIvaForm110Str = existing.rcIvaForm110TaxCredit
            rcIvaPriorStr = existing.rcIvaPriorBalance
            usedVacationsStr = existing.usedVacationDays
            avg3MonthsStr = existing.lastThreeMonthsAvgSalary ?: ""
        } else {
            workedDaysStr = "30"
            unpaidAbsenceStr = "0"
            overtimeDayStr = "0"
            nightHoursStr = "0"
            holidayHoursStr = "0"
            sundayHoursStr = "0"
            otherIncomeStr = "0"
            viaticosStr = "0"
            advancesStr = "0"
            authDeductionsStr = "0"
            rcIvaForm110Str = "0"
            rcIvaPriorStr = "0"
            usedVacationsStr = "0"
            avg3MonthsStr = ""
        }
        formError = null
    }

    fun buildInputOrNull(): Pair<MonthlyEntryInput?, String?> {
        val workedDays = workedDaysStr.trim().toIntOrNull()
            ?: return null to "Días trabajados debe ser un número entero (0-30)."
        val absences = unpaidAbsenceStr.trim().toIntOrNull()
            ?: return null to "Ausencias sin goce debe ser un número entero (0-30)."
        if (workedDays !in 0..30 || absences !in 0..30) {
            return null to "Días trabajados y ausencias deben estar entre 0 y 30."
        }
        if (workedDays == 0 && absences == 0) {
            return null to "Indique días trabajados o días de ausencia sin goce en el período."
        }
        if (workedDays < 30 && workedDays + absences > 30) {
            return null to "La suma de días trabajados y ausencias sin goce no puede superar 30 días."
        }
        val overtime = parseNonNeg(overtimeDayStr, "Horas extras diurnas") ?: return null to "Horas extras diurnas inválidas o negativas."
        val night = parseNonNeg(nightHoursStr, "Horas nocturnas") ?: return null to "Horas nocturnas inválidas o negativas."
        val holiday = parseNonNeg(holidayHoursStr, "Feriados") ?: return null to "Horas en feriado inválidas o negativas."
        val sunday = parseNonNeg(sundayHoursStr, "Domingos") ?: return null to "Horas en domingo inválidas o negativas."
        val otherInc = parseNonNeg(otherIncomeStr, "Otros ingresos") ?: return null to "Otros ingresos inválidos o negativos."
        val viaticos = parseNonNeg(viaticosStr, "Viáticos") ?: return null to "Viáticos inválidos o negativos."
        val advances = parseNonNeg(advancesStr, "Anticipos") ?: return null to "Anticipos inválidos o negativos."
        val authDed = parseNonNeg(authDeductionsStr, "Descuentos") ?: return null to "Descuentos autorizados inválidos o negativos."
        val form110 = parseNonNeg(rcIvaForm110Str, "Form. 110") ?: return null to "Crédito Form. 110 inválido o negativo."
        val priorBal = parseNonNeg(rcIvaPriorStr, "Saldo anterior") ?: return null to "Saldo RC-IVA anterior inválido o negativo."
        val usedVac = parseNonNeg(usedVacationsStr, "Vacaciones usadas") ?: return null to "Días de vacación inválidos o negativos."
        val avg3m = if (avg3MonthsStr.isBlank()) null else {
            val v = MoneyFormatter.parseInput(avg3MonthsStr)
            if (v == null || v < BigDecimal.ZERO) return null to "Promedio 3 meses inválido." else v
        }

        return MonthlyEntryInput(
            periodYear = year,
            periodMonth = month,
            workedDays = workedDays,
            unpaidAbsenceDays = absences,
            overtimeDayHours = overtime,
            nightHours = night,
            holidayHours = holiday,
            sundayHours = sunday,
            otherTaxableIncome = otherInc,
            allowancesViaticos = viaticos,
            advances = advances,
            authorizedDeductions = authDed,
            rcIvaForm110TaxCredit = form110,
            rcIvaPriorBalance = priorBal,
            usedVacationDays = usedVac,
            lastThreeMonthsAvgSalary = avg3m
        ) to null
    }

    // Live calculation preview whenever fields change
    LaunchedEffect(
        selectedWorker,
        workedDaysStr, unpaidAbsenceStr, overtimeDayStr, nightHoursStr,
        holidayHoursStr, sundayHoursStr, otherIncomeStr, viaticosStr,
        advancesStr, authDeductionsStr, rcIvaForm110Str, rcIvaPriorStr,
        usedVacationsStr, avg3MonthsStr
    ) {
        val w = selectedWorker
        if (w == null) {
            previewResult = null
            return@LaunchedEffect
        }
        val (input, err) = buildInputOrNull()
        if (input != null) {
            formError = null
            previewResult = runCatching { onPreviewCalculation(w, input) }.getOrNull()
        } else {
            formError = err
            previewResult = null
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Registro mensual", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${BolivianMonths.nameOf(month)} $year",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.card)
            )
        }
    ) { innerPadding ->
        if (activeWorkers.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                NuvoraEmptyState(
                    icon = Icons.Outlined.PersonOutline,
                    title = "No hay trabajadores activos",
                    message = "Registre al menos un trabajador activo en el módulo Personal antes de procesar la planilla mensual.",
                    actionText = "Ir a Personal",
                    onAction = onGoToWorkers
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isPeriodClosed) {
                    item {
                        Surface(
                            color = colors.error.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = colors.error)
                                Text(
                                    text = "Este período está cerrado y protegido. Para guardar modificaciones primero realice una reapertura controlada desde Planillas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error
                                )
                            }
                        }
                    }
                }

                // Worker Selector & Permanent Data
                item {
                    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "1. Trabajador y datos permanentes",
                                subtitle = "Recuperados automáticamente de la ficha"
                            )
                            EnumSelectorDropdown(
                                label = "Seleccionar trabajador activo",
                                selectedLabel = selectedWorker?.let { "${it.fullName} (CI ${it.documentId})" } ?: "",
                                options = activeWorkers,
                                labelOf = { "${it.fullName} — CI ${it.documentId}" },
                                onSelected = { selectedWorker = it }
                            )
                            selectedWorker?.let { w ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Haber básico:", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                    Text(
                                        MoneyFormatter.formatBs(BigDecimal(w.basicSalary)),
                                        style = NuvoraMoneyInlineStyle.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                }
                                Text(
                                    text = "Ingreso: ${w.hireDateIso} • Tipo: ${w.workerType} • Jornada: ${w.workShiftType}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Variable concepts inputs
                item {
                    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "2. Asistencia y horas",
                                subtitle = "Mes comercial de 30 días"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = workedDaysStr,
                                    onValueChange = { workedDaysStr = it },
                                    label = "Días trabajados",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    testTag = "entry_worked_days"
                                )
                                NuvoraTextField(
                                    value = unpaidAbsenceStr,
                                    onValueChange = { unpaidAbsenceStr = it },
                                    label = "Ausencias s/ goce",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            NuvoraTextField(
                                value = overtimeDayStr,
                                onValueChange = { overtimeDayStr = it },
                                label = "Horas extras diurnas (Art. 55 LGT — 100%)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                testTag = "entry_overtime_day"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = nightHoursStr,
                                    onValueChange = { nightHoursStr = it },
                                    label = "Horas nocturnas",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                NuvoraTextField(
                                    value = holidayHoursStr,
                                    onValueChange = { holidayHoursStr = it },
                                    label = "Feriados (h)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            NuvoraTextField(
                                value = sundayHoursStr,
                                onValueChange = { sundayHoursStr = it },
                                label = "Domingos trabajados (h)",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                supportingText = "Horas nocturnas, feriados y domingos quedan marcados como pendientes de revisión normativa hasta validar su regla específica."
                            )
                        }
                    }
                }

                item {
                    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "3. Ingresos, descuentos y RC-IVA",
                                subtitle = "Conceptos monetarios en Bolivianos (Bs)"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = otherIncomeStr,
                                    onValueChange = { otherIncomeStr = it },
                                    label = "Otros ingresos (Bs)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                NuvoraTextField(
                                    value = viaticosStr,
                                    onValueChange = { viaticosStr = it },
                                    label = "Viáticos / Refrig.",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = advancesStr,
                                    onValueChange = { advancesStr = it },
                                    label = "Anticipos (Bs)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                NuvoraTextField(
                                    value = authDeductionsStr,
                                    onValueChange = { authDeductionsStr = it },
                                    label = "Descuentos aut. (Bs)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = rcIvaForm110Str,
                                    onValueChange = { rcIvaForm110Str = it },
                                    label = "Créd. Form. 110 (Bs)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f),
                                    testTag = "entry_form110"
                                )
                                NuvoraTextField(
                                    value = rcIvaPriorStr,
                                    onValueChange = { rcIvaPriorStr = it },
                                    label = "Saldo ant. RC-IVA",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NuvoraTextField(
                                    value = usedVacationsStr,
                                    onValueChange = { usedVacationsStr = it },
                                    label = "Vacaciones usadas (d)",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                NuvoraTextField(
                                    value = avg3MonthsStr,
                                    onValueChange = { avg3MonthsStr = it },
                                    label = "Prom. 3 meses (op.)",
                                    placeholder = "Auto = Total ganado",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Live Preview Card
                item {
                    if (formError != null) {
                        NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = formError!!,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.error
                            )
                        }
                    } else if (previewResult != null) {
                        val res = previewResult!!
                        NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.Calculate, contentDescription = null, tint = colors.techGreen)
                                    Text(
                                        text = "Previsualización Nuvora Payroll Engine",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                }
                                PreviewRow("Total ganado", MoneyFormatter.formatBs(res.totalGanado), colors.textPrimary)
                                PreviewRow("SIP (12,71%)", MoneyFormatter.formatBs(res.sipTotal), colors.textSecondary)
                                PreviewRow("Aporte Nacional Solidario", MoneyFormatter.formatBs(res.ansTotal), colors.textSecondary)
                                PreviewRow("RC-IVA neto retenido", MoneyFormatter.formatBs(res.rcIvaNetPayable), colors.textSecondary)
                                PreviewRow("Líquido pagable", MoneyFormatter.formatBs(res.netPayable), colors.success, bold = true)
                                PreviewRow("Cargas patronales", MoneyFormatter.formatBs(res.employerChargesTotal), colors.textSecondary)
                                PreviewRow("Provisiones (Ag. + Ind.)", MoneyFormatter.formatBs(res.provisionsTotal), colors.textSecondary)
                                PreviewRow("Costo total empresa", MoneyFormatter.formatBs(res.totalEmployerCost), colors.primaryAction, bold = true)

                                if (res.hasPendingReviewItems || res.validationWarnings.isNotEmpty()) {
                                    Surface(
                                        color = colors.warning.copy(alpha = 0.14f),
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = colors.warning)
                                                Text("Observaciones del motor:", style = MaterialTheme.typography.labelLarge, color = colors.warning)
                                            }
                                            (res.pendingReviewReasons + res.validationWarnings).forEach { msg ->
                                                Text("• $msg", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Save Button
                item {
                    NuvoraPrimaryButton(
                        text = if (isPeriodClosed) "Período cerrado (solo lectura)" else "Guardar cálculo en planilla",
                        icon = Icons.Outlined.Save,
                        enabled = !isPeriodClosed && selectedWorker != null && formError == null && previewResult != null,
                        onClick = {
                            val w = selectedWorker ?: return@NuvoraPrimaryButton
                            val (input, err) = buildInputOrNull()
                            if (input == null) {
                                formError = err
                                return@NuvoraPrimaryButton
                            }
                            onSaveEntry(
                                year,
                                month,
                                w.id,
                                input,
                                { _ -> onBack() },
                                { msg -> formError = msg }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "entry_save_button"
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    bold: Boolean = false
) {
    val colors = NuvoraThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Text(
            text = value,
            style = if (bold) NuvoraMoneyCardStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize) else NuvoraMoneyInlineStyle,
            color = valueColor
        )
    }
}

private fun parseNonNeg(raw: String, label: String): BigDecimal? {
    if (raw.isBlank()) return BigDecimal.ZERO
    val parsed = MoneyFormatter.parseInput(raw) ?: return null
    return if (parsed < BigDecimal.ZERO) null else parsed
}
