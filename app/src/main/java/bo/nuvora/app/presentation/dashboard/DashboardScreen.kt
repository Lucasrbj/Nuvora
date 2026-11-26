package bo.nuvora.app.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraMoneyCardStyle
import bo.nuvora.app.core.designsystem.NuvoraMoneyHeroStyle
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraSecondaryButton
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.PeriodStatusBadge
import bo.nuvora.app.core.designsystem.SectionHeader
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.presentation.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    uiState: MainUiState,
    onSelectMonth: (Int) -> Unit,
    onNavigateToWorkers: () -> Unit,
    onNavigateToNewPayroll: () -> Unit,
    onNavigateToPayrollList: () -> Unit,
    onNavigateToReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    val selectedYear = uiState.preferences.selectedYear
    val selectedMonth = uiState.preferences.selectedMonth
    val activeWorkersCount = uiState.workers.count { it.status == WorkerStatus.ACTIVO.name }
    val totalWorkersCount = uiState.workers.size
    val periodStatus = PeriodStatus.entries.firstOrNull { it.name == uiState.selectedPeriod?.status }
        ?: PeriodStatus.SIN_REGISTRO
    val totals = uiState.selectedPeriodTotals
    val hasProcessedPayroll = totals.workerCount > 0
    val auditDateFormatter = remember {
        SimpleDateFormat("dd/MM HH:mm", Locale.forLanguageTag("es-BO"))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Active management & period banner
        item {
            NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiState.activeManagement?.companyName ?: "Mi Empresa Bolivia",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Gestión $selectedYear • ${BolivianMonths.nameOf(selectedMonth)} • SMN ${MoneyFormatter.formatBs(uiState.activeRules.smnAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        PeriodStatusBadge(status = periodStatus)
                    }

                    // Quick Month selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BolivianMonths.months.forEach { (monthNum, monthName) ->
                            val isSelected = monthNum == selectedMonth
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectMonth(monthNum) },
                                label = { Text(monthName.take(3)) },
                                modifier = Modifier.testTag("dashboard_month_$monthNum")
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                NuvoraPrimaryButton(
                    text = "Nueva planilla",
                    icon = Icons.Outlined.Add,
                    onClick = onNavigateToNewPayroll,
                    modifier = Modifier.weight(1f),
                    testTag = "dashboard_new_payroll_button"
                )
                NuvoraSecondaryButton(
                    text = "Personal ($activeWorkersCount)",
                    icon = Icons.Outlined.PersonAdd,
                    onClick = onNavigateToWorkers,
                    modifier = Modifier.weight(1f),
                    testTag = "dashboard_workers_button"
                )
            }
        }

        // Financial KPIs or Honest Uncalculated Empty State
        if (!hasProcessedPayroll) {
            item {
                NuvoraEmptyState(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "Sin planilla procesada en ${BolivianMonths.nameOf(selectedMonth)} $selectedYear",
                    message = "Todos los indicadores financieros de este período figuran como no calculados. Registre trabajadores (${totalWorkersCount} en nómina) y procese la planilla mensual para ver montos reales.",
                    actionText = if (activeWorkersCount == 0) "Registrar primer trabajador" else "Procesar planilla del mes",
                    onAction = if (activeWorkersCount == 0) onNavigateToWorkers else onNavigateToNewPayroll
                )
            }

            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Trabajadores registrados", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Text(
                                text = "$totalWorkersCount total ($activeWorkersCount activos)",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Estado: No calculado",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.warning
                        )
                    }
                }
            }
        } else {
            // Real calculated hero card
            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "COSTO TOTAL EMPRESA — ${BolivianMonths.nameOf(selectedMonth).uppercase()} $selectedYear",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Text(
                            text = MoneyFormatter.formatBs(totals.totalEmployerCost),
                            style = NuvoraMoneyHeroStyle,
                            color = colors.primaryAction
                        )
                        Text(
                            text = "Costo directo: ${MoneyFormatter.formatBs(totals.directEmployerCost)} • ${totals.workerCount} trabajador(es) procesado(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        if (totals.hasPendingReview) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.warning.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = colors.warning, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Existen conceptos pendientes de revisión normativa en este período.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.warning
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Financial Breakdown Grid (2-column pairs)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Total ganado",
                            value = MoneyFormatter.formatBs(totals.totalGanado),
                            accentColor = colors.primaryAction,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Líquido pagable",
                            value = MoneyFormatter.formatBs(totals.netPayable),
                            accentColor = colors.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Retenciones laborales",
                            value = MoneyFormatter.formatBs(totals.totalLaborDeductions),
                            accentColor = colors.warning,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Cargas patronales",
                            value = MoneyFormatter.formatBs(totals.employerCharges),
                            accentColor = colors.techGreen,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KpiMetricCard(
                            title = "Provisiones (Ag. + Ind.)",
                            value = MoneyFormatter.formatBs(totals.provisions),
                            accentColor = colors.cyanAccent,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Trabajadores",
                            value = "${totals.workerCount} / $activeWorkersCount activos",
                            accentColor = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                NuvoraSecondaryButton(
                    text = "Ver planilla general del período",
                    icon = Icons.Outlined.Assignment,
                    onClick = onNavigateToPayrollList,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "dashboard_view_payroll_button"
                )
            }
        }

        // Latest Periods Status Overview
        item {
            SectionHeader(
                title = "Estado de períodos $selectedYear",
                subtitle = "Resumen de los 12 meses de la gestión",
                trailing = {
                    Text(
                        text = "Ver anual",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primaryAction,
                        modifier = Modifier
                            .clickable(onClick = onNavigateToReports)
                            .padding(8.dp)
                    )
                }
            )
        }

        item {
            val nonEmptyPeriods = uiState.periods.filter { it.status != PeriodStatus.SIN_REGISTRO.name }
            if (nonEmptyPeriods.isEmpty()) {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = colors.textSecondary)
                        Text(
                            text = "Los 12 períodos de $selectedYear están habilitados y sin registros aún.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    nonEmptyPeriods.take(4).forEach { period ->
                        val pStatus = PeriodStatus.entries.firstOrNull { it.name == period.status } ?: PeriodStatus.SIN_REGISTRO
                        NuvoraCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                onSelectMonth(period.month)
                                onNavigateToPayrollList()
                            },
                            contentPadding = 12.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${BolivianMonths.nameOf(period.month)} ${period.managementYear}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                PeriodStatusBadge(status = pStatus)
                            }
                        }
                    }
                }
            }
        }

        // Recent Activity (Audit Events)
        item {
            SectionHeader(
                title = "Actividad reciente",
                subtitle = "Registro de auditoría local"
            )
        }

        if (uiState.auditEvents.isEmpty()) {
            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.textSecondary)
                        Text("Sin eventos recientes registrados.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                }
            }
        } else {
            items(uiState.auditEvents.take(5), key = { it.id }) { event ->
                val dateFmt = auditDateFormatter.format(Date(event.timestamp))
                NuvoraCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = colors.techGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = event.summary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = dateFmt,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = event.details,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    NuvoraCard(modifier = modifier, contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .height(3.dp)
                    .width(28.dp)
                    .background(accentColor, RoundedCornerShape(2.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = NuvoraMoneyCardStyle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
