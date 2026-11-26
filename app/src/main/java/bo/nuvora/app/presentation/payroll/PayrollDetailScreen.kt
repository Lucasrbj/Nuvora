package bo.nuvora.app.presentation.payroll

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.designsystem.ConfirmActionDialog
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraMoneyHeroStyle
import bo.nuvora.app.core.designsystem.NuvoraMoneyInlineStyle
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.SectionHeader
import bo.nuvora.app.core.designsystem.ValidationBadge
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.WorkerEntity
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.LineCategory
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.presentation.MainUiState
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayrollDetailScreen(
    entryId: Long,
    uiState: MainUiState,
    onLoadEntry: suspend (Long) -> PayrollEntryEntity?,
    onLoadWorker: suspend (Long) -> WorkerEntity?,
    observeLines: (Long) -> Flow<List<PayrollLineEntity>>,
    onEditEntry: (Long) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = NuvoraThemeTokens.colors
    var entry by remember { mutableStateOf<PayrollEntryEntity?>(null) }
    var worker by remember { mutableStateOf<WorkerEntity?>(null) }
    val lines by observeLines(entryId).collectAsStateWithLifecycle(initialValue = emptyList())
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val periodClosed = uiState.selectedPeriod?.status == PeriodStatus.CERRADO.name

    LaunchedEffect(entryId) {
        val loaded = onLoadEntry(entryId)
        entry = loaded
        worker = if (loaded != null) onLoadWorker(loaded.workerId) else null
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(worker?.fullName ?: "Resultado individual", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${BolivianMonths.nameOf(uiState.preferences.selectedMonth)} ${uiState.preferences.selectedYear} • Reglas v${entry?.ruleVersionUsed ?: 1}",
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
                actions = {
                    if (!periodClosed && entry != null) {
                        IconButton(
                            onClick = { onEditEntry(entry!!.workerId) },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Editar planilla individual")
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Eliminar registro", tint = colors.error)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.card)
            )
        }
    ) { innerPadding ->
        val currentEntry = entry
        if (currentEntry == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Cargando desglose financiero...", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            }
        } else {
            val groupedLines = remember(lines) {
                LineCategory.entries.mapNotNull { cat ->
                    val catLines = lines.filter { it.category == cat.name }
                    if (catLines.isEmpty()) null else cat to catLines
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Net Payable & Employer Cost Summary
                item {
                    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            worker?.let { w ->
                                val wType = WorkerType.entries.firstOrNull { it.name == w.workerType } ?: WorkerType.EMPLEADO
                                val hireDisplay = NuvoraDate.parseIsoOrNull(w.hireDateIso)?.toDisplayString() ?: w.hireDateIso
                                Text(
                                    text = "CI: ${w.documentId} • ${wType.label} • Ingreso: $hireDisplay",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Text("LÍQUIDO PAGABLE AL TRABAJADOR", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Text(
                                text = MoneyFormatter.formatBs(BigDecimal(currentEntry.netPayable)),
                                style = NuvoraMoneyHeroStyle,
                                color = colors.success
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Total ganado: ${MoneyFormatter.formatBs(BigDecimal(currentEntry.totalGanado))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Costo empresa: ${MoneyFormatter.formatBs(BigDecimal(currentEntry.totalEmployerCost))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primaryAction
                                )
                            }
                            if (BigDecimal(currentEntry.rcIvaNewCarryForwardBalance) > BigDecimal.ZERO) {
                                Text(
                                    text = "Saldo a favor RC-IVA p/ siguiente mes: ${MoneyFormatter.formatBs(BigDecimal(currentEntry.rcIvaNewCarryForwardBalance))}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.techGreen
                                )
                            }
                        }
                    }
                }

                // Sections A through F
                groupedLines.forEach { (category, catLines) ->
                    item(key = "header_${category.name}") {
                        SectionHeader(title = category.label)
                    }
                    items(catLines, key = { it.id }) { line ->
                        ConceptLineDetailCard(line = line)
                    }
                }

                // Separate Vacation Record
                item {
                    SectionHeader(
                        title = "Control de Vacaciones (Registro separado)",
                        subtitle = "No sumado al costo mensual para evitar duplicidad"
                    )
                    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Antigüedad computable", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                Text("${currentEntry.seniorityYears} años", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Derecho anual (Art. 44 LGT)", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                Text("${currentEntry.vacationAnnualDays} días hábiles", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Utilizados en período", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                                Text("${currentEntry.usedVacationDays} días", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Días pendientes", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                Text("${currentEntry.vacationPendingDays} días", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.techGreen)
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "Eliminar registro de planilla",
            message = "¿Desea quitar este cálculo del período abierto? Podrá volver a procesarlo en cualquier momento.",
            confirmText = "Eliminar",
            isDestructive = true,
            onConfirm = {
                onDeleteEntry(entryId)
                showDeleteConfirm = false
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun ConceptLineDetailCard(line: PayrollLineEntity) {
    val colors = NuvoraThemeTokens.colors
    var expanded by remember { mutableStateOf(false) }
    val statusEnum = LegalValidationStatus.entries.firstOrNull { it.name == line.validationStatus }
        ?: LegalValidationStatus.VERIFICADO

    NuvoraCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        contentPadding = 14.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = line.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    ValidationBadge(status = statusEnum)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = MoneyFormatter.formatBs(BigDecimal(line.amount)),
                        style = NuvoraMoneyInlineStyle.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryAction
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = "Ver procedimiento",
                        tint = colors.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Base: ${MoneyFormatter.formatBs(BigDecimal(line.taxableBase))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Tasa: ${line.percentageOrRate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceSecondary, MaterialTheme.shapes.small)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Fórmula: ${line.formulaDescription}", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    Text("Procedimiento: ${line.calculationProcedure}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text("Fuente: ${line.normativeSource} (${line.normativeReference})", style = MaterialTheme.typography.labelSmall, color = colors.techGreen)
                }
            }
        }
    }
}
