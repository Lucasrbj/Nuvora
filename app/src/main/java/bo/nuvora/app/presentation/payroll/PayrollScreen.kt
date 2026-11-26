package bo.nuvora.app.presentation.payroll

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.designsystem.ConfirmActionDialog
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraMoneyInlineStyle
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraSecondaryButton
import bo.nuvora.app.core.designsystem.NuvoraTextField
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.PeriodStatusBadge
import bo.nuvora.app.core.designsystem.StatusPill
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.repositories.PeriodEntryWithWorker
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.presentation.MainUiState
import java.math.BigDecimal

private enum class PayrollFilter(val label: String) {
    TODOS("Todos"),
    VERIFICADOS("Verificados"),
    CON_REVISION("Con revisión")
}

@Composable
fun PayrollScreen(
    uiState: MainUiState,
    onSelectMonth: (Int) -> Unit,
    onOpenNewEntry: () -> Unit,
    onCalculateGeneral: (Int, Int) -> Unit,
    onOpenEntryDetail: (Long) -> Unit,
    onClosePeriod: (Int, Int) -> Unit,
    onReopenPeriod: (Int, Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    val year = uiState.preferences.selectedYear
    val month = uiState.preferences.selectedMonth
    val periodStatus = PeriodStatus.entries.firstOrNull { it.name == uiState.selectedPeriod?.status }
        ?: PeriodStatus.SIN_REGISTRO
    val isClosed = periodStatus == PeriodStatus.CERRADO

    val pendingActiveWorkersCount = remember(uiState.workers, uiState.selectedPeriodEntries) {
        val processedIds = uiState.selectedPeriodEntries.map { it.worker.id }.toSet()
        uiState.workers.count { it.status == WorkerStatus.ACTIVO.name && it.id !in processedIds }
    }

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PayrollFilter.TODOS) }
    var showCloseConfirm by remember { mutableStateOf(false) }
    var showReopenDialog by remember { mutableStateOf(false) }
    var showGeneralCalcConfirm by remember { mutableStateOf(false) }

    val filteredEntries = remember(uiState.selectedPeriodEntries, searchQuery, filter) {
        uiState.selectedPeriodEntries.filter { item ->
            val matchesFilter = when (filter) {
                PayrollFilter.TODOS -> true
                PayrollFilter.VERIFICADOS -> !item.entry.hasPendingReview
                PayrollFilter.CON_REVISION -> item.entry.hasPendingReview
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                item.worker.fullName.lowercase().contains(q) ||
                item.worker.documentId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        floatingActionButton = {
            if (!isClosed) {
                FloatingActionButton(
                    onClick = onOpenNewEntry,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_payroll_entry_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Registrar cálculo en planilla")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Period header + month switcher + close/reopen
            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Planilla ${BolivianMonths.nameOf(month)} $year",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${uiState.selectedPeriodEntries.size} trabajador(es) procesado(s) • Reglas v${uiState.activeRules.version}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            PeriodStatusBadge(status = periodStatus)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BolivianMonths.months.forEach { (mNum, mName) ->
                                FilterChip(
                                    selected = mNum == month,
                                    onClick = { onSelectMonth(mNum) },
                                    label = { Text(mName.take(3)) }
                                )
                            }
                        }

                        if (!isClosed && pendingActiveWorkersCount > 0) {
                            NuvoraPrimaryButton(
                                text = "Cálculo general ($pendingActiveWorkersCount pendientes)",
                                icon = Icons.Outlined.Calculate,
                                onClick = { showGeneralCalcConfirm = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "calculate_general_button"
                            )
                        }

                        if (uiState.selectedPeriodEntries.isNotEmpty()) {
                            if (isClosed) {
                                NuvoraSecondaryButton(
                                    text = "Reabrir período (controlado)",
                                    icon = Icons.Outlined.LockOpen,
                                    onClick = { showReopenDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "reopen_period_button"
                                )
                            } else {
                                NuvoraSecondaryButton(
                                    text = "Cerrar período y proteger datos",
                                    icon = Icons.Outlined.Lock,
                                    onClick = { showCloseConfirm = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "close_period_button"
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.selectedPeriodEntries.isNotEmpty()) {
                item {
                    val totals = uiState.selectedPeriodTotals
                    NuvoraCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Resumen consolidado del período",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMiniCell("Total ganado", MoneyFormatter.formatBs(totals.totalGanado), colors.textPrimary)
                                SummaryMiniCell("Líquido pagable", MoneyFormatter.formatBs(totals.netPayable), colors.success)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SummaryMiniCell("Retenciones", MoneyFormatter.formatBs(totals.totalLaborDeductions), colors.warning)
                                SummaryMiniCell("Costo total empresa", MoneyFormatter.formatBs(totals.totalEmployerCost), colors.primaryAction)
                            }
                        }
                    }
                }

                item {
                    NuvoraTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Buscar en planilla",
                        placeholder = "Nombre o CI del trabajador",
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Limpiar")
                                }
                            }
                        } else null
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PayrollFilter.entries.forEach { option ->
                            FilterChip(
                                selected = filter == option,
                                onClick = { filter = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    NuvoraEmptyState(
                        icon = Icons.Outlined.Assignment,
                        title = "Sin registros en ${BolivianMonths.nameOf(month)} $year",
                        message = if (isClosed) {
                            "Este período está cerrado."
                        } else {
                            "Agregue un trabajador activo para calcular sus ingresos, retenciones, cargas patronales y costo empresa."
                        },
                        actionText = if (!isClosed) "Calcular trabajador" else null,
                        onAction = if (!isClosed) onOpenNewEntry else null
                    )
                }
            } else {
                items(filteredEntries, key = { it.entry.id }) { item ->
                    PayrollWorkerSummaryCard(
                        item = item,
                        onClick = { onOpenEntryDetail(item.entry.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showCloseConfirm) {
        ConfirmActionDialog(
            title = "Cerrar período ${BolivianMonths.nameOf(month)} $year",
            message = "Al cerrar el período se bloquean ediciones sobre los cálculos históricos. Para modificarlo posteriormente se requerirá una reapertura controlada registrada en auditoría.",
            confirmText = "Cerrar período",
            onConfirm = {
                onClosePeriod(year, month)
                showCloseConfirm = false
            },
            onDismiss = { showCloseConfirm = false }
        )
    }

    if (showGeneralCalcConfirm) {
        ConfirmActionDialog(
            title = "Cálculo general — ${BolivianMonths.nameOf(month)} $year",
            message = "Se calculará automáticamente la planilla mensual (30 días trabajados sin novedades extraordinarias) para los $pendingActiveWorkersCount trabajador(es) activo(s) pendientes, conservando sin cambios los trabajadores ya calculados.",
            confirmText = "Calcular todos",
            onConfirm = {
                onCalculateGeneral(year, month)
                showGeneralCalcConfirm = false
            },
            onDismiss = { showGeneralCalcConfirm = false }
        )
    }

    if (showReopenDialog) {
        ReopenPeriodDialog(
            periodLabel = "${BolivianMonths.nameOf(month)} $year",
            onConfirm = { reason ->
                onReopenPeriod(year, month, reason)
                showReopenDialog = false
            },
            onDismiss = { showReopenDialog = false }
        )
    }
}

@Composable
private fun PayrollWorkerSummaryCard(
    item: PeriodEntryWithWorker,
    onClick: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    val e = item.entry
    val w = item.worker

    NuvoraCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payroll_card_${w.id}"),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = w.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "CI: ${w.documentId} • ${e.workedDays} días • Antigüedad: ${e.seniorityYears} años",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
                if (e.hasPendingReview) {
                    StatusPill(label = "Revisión", tint = colors.warning)
                } else {
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Ver desglose",
                        tint = colors.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryMiniCell("Total ganado", MoneyFormatter.formatBs(BigDecimal(e.totalGanado)), colors.textPrimary)
                SummaryMiniCell("Retenciones", MoneyFormatter.formatBs(BigDecimal(e.totalLaborDeductions)), colors.warning)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryMiniCell("Líquido pagable", MoneyFormatter.formatBs(BigDecimal(e.netPayable)), colors.success)
                SummaryMiniCell("Costo empresa", MoneyFormatter.formatBs(BigDecimal(e.totalEmployerCost)), colors.primaryAction)
            }

            if (e.hasPendingReview) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Contiene conceptos especiales pendientes de revisión normativa.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.warning
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryMiniCell(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    val colors = NuvoraThemeTokens.colors
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        Text(value, style = NuvoraMoneyInlineStyle.copy(fontWeight = FontWeight.SemiBold), color = valueColor)
    }
}

@Composable
private fun ReopenPeriodDialog(
    periodLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reapertura controlada — $periodLabel", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Esta acción quedará registrada en la auditoría interna. Indique el motivo formal de la reapertura:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                NuvoraTextField(
                    value = reason,
                    onValueChange = { reason = it; error = null },
                    label = "Motivo de reapertura",
                    placeholder = "Ej. Corrección de Form. 110 presentado",
                    isError = error != null,
                    supportingText = error,
                    singleLine = false
                )
            }
        },
        confirmButton = {
            NuvoraPrimaryButton(
                text = "Reabrir",
                onClick = {
                    if (reason.trim().length < 6) {
                        error = "Ingrese al menos 6 caracteres como motivo."
                    } else {
                        onConfirm(reason.trim())
                    }
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
