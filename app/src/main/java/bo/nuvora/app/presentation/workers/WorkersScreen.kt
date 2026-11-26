package bo.nuvora.app.presentation.workers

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.designsystem.ConfirmActionDialog
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraMoneyInlineStyle
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraTextField
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.StatusPill
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.entities.WorkerEntity
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import bo.nuvora.app.presentation.MainUiState
import java.math.BigDecimal

private enum class WorkerFilter(val label: String) {
    TODOS("Todos"),
    ACTIVOS("Activos"),
    RETIRADOS("Retirados")
}

@Composable
fun WorkersScreen(
    uiState: MainUiState,
    onSaveWorker: (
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
    ) -> Unit,
    onRetireWorker: (Long) -> Unit,
    onReactivateWorker: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(WorkerFilter.ACTIVOS) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var workerToRetire by remember { mutableStateOf<WorkerEntity?>(null) }

    val filteredWorkers = remember(uiState.workers, searchQuery, filter) {
        uiState.workers.filter { w ->
            val matchesFilter = when (filter) {
                WorkerFilter.TODOS -> true
                WorkerFilter.ACTIVOS -> w.status == WorkerStatus.ACTIVO.name
                WorkerFilter.RETIRADOS -> w.status == WorkerStatus.RETIRADO.name
            }
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                w.fullName.lowercase().contains(q) ||
                w.documentId.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingWorker = null
                    showFormDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_worker_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Registrar trabajador")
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
            item {
                NuvoraTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Buscar trabajador",
                    placeholder = "Nombre completo o CI",
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    } else null,
                    testTag = "workers_search_input"
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkerFilter.entries.forEach { option ->
                        val count = when (option) {
                            WorkerFilter.TODOS -> uiState.workers.size
                            WorkerFilter.ACTIVOS -> uiState.workers.count { it.status == WorkerStatus.ACTIVO.name }
                            WorkerFilter.RETIRADOS -> uiState.workers.count { it.status == WorkerStatus.RETIRADO.name }
                        }
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text("${option.label} ($count)") }
                        )
                    }
                }
            }

            if (filteredWorkers.isEmpty()) {
                item {
                    NuvoraEmptyState(
                        icon = Icons.Outlined.PersonOutline,
                        title = if (uiState.workers.isEmpty()) "Sin trabajadores registrados" else "Sin resultados",
                        message = if (uiState.workers.isEmpty()) {
                            "Registre a los trabajadores permanentes de la empresa para calcular planillas mensuales."
                        } else {
                            "No se encontraron trabajadores que coincidan con el filtro aplicado."
                        },
                        actionText = if (uiState.workers.isEmpty()) "Registrar trabajador" else null,
                        onAction = if (uiState.workers.isEmpty()) {
                            {
                                editingWorker = null
                                showFormDialog = true
                            }
                        } else null
                    )
                }
            } else {
                items(filteredWorkers, key = { it.id }) { worker ->
                    WorkerItemCard(
                        worker = worker,
                        periodYear = uiState.preferences.selectedYear,
                        periodMonth = uiState.preferences.selectedMonth,
                        onEdit = {
                            editingWorker = worker
                            showFormDialog = true
                        },
                        onRequestRetire = { workerToRetire = worker },
                        onReactivate = { onReactivateWorker(worker.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showFormDialog) {
        val defaultMgmtClassification = CompanyClassification.entries.firstOrNull {
            it.name == uiState.activeManagement?.companyClassification
        } ?: CompanyClassification.GENERAL
        val defaultMgmtActivity = EconomicActivity.entries.firstOrNull {
            it.name == uiState.activeManagement?.economicActivity
        } ?: EconomicActivity.COMERCIO_SERVICIOS

        WorkerFormDialog(
            editingWorker = editingWorker,
            periodYear = uiState.preferences.selectedYear,
            periodMonth = uiState.preferences.selectedMonth,
            defaultClassification = defaultMgmtClassification,
            defaultActivity = defaultMgmtActivity,
            onDismiss = { showFormDialog = false },
            onSave = onSaveWorker
        )
    }

    workerToRetire?.let { target ->
        ConfirmActionDialog(
            title = "Confirmar retiro lógico",
            message = "¿Desea marcar a ${target.fullName} (CI ${target.documentId}) como Retirado? Sus planillas históricas se conservarán intactas sin eliminarse.",
            confirmText = "Retirar trabajador",
            isDestructive = true,
            onConfirm = {
                onRetireWorker(target.id)
                workerToRetire = null
            },
            onDismiss = { workerToRetire = null }
        )
    }
}

@Composable
private fun WorkerItemCard(
    worker: WorkerEntity,
    periodYear: Int,
    periodMonth: Int,
    onEdit: () -> Unit,
    onRequestRetire: () -> Unit,
    onReactivate: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    val isActive = worker.status == WorkerStatus.ACTIVO.name
    val hireDate = NuvoraDate.parseIsoOrNull(worker.hireDateIso)
    val years = hireDate?.completedYearsUntil(NuvoraDate.endOfMonth(periodYear, periodMonth)) ?: 0
    val seniorityPct = BolivianLaborRules.seniorityBonusPercentage(years)
    val workerType = WorkerType.entries.firstOrNull { it.name == worker.workerType } ?: WorkerType.EMPLEADO
    val classification = CompanyClassification.entries.firstOrNull { it.name == worker.companyClassification } ?: CompanyClassification.GENERAL

    NuvoraCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = worker.fullName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "CI: ${worker.documentId} • ${workerType.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
                StatusPill(
                    label = if (isActive) "Activo" else "Retirado",
                    tint = if (isActive) colors.success else colors.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Haber básico mensual", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text(
                        text = MoneyFormatter.formatBs(BigDecimal(worker.basicSalary)),
                        style = NuvoraMoneyInlineStyle.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryAction
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Ingreso: ${hireDate?.toDisplayString() ?: worker.hireDateIso}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Antigüedad: $years años (${MoneyFormatter.formatDecimal(seniorityPct)}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.techGreen
                    )
                }
            }

            Text(
                text = classification.label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )

            if (!isActive && !worker.retirementDateIso.isNullOrBlank()) {
                val retiredDate = NuvoraDate.parseIsoOrNull(worker.retirementDateIso)
                Text(
                    text = "Fecha de retiro: ${retiredDate?.toDisplayString() ?: worker.retirementDateIso}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Editar")
                }
                if (isActive) {
                    TextButton(onClick = onRequestRetire) {
                        Icon(Icons.Outlined.PersonOff, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.error)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retirar", color = colors.error)
                    }
                } else {
                    TextButton(onClick = onReactivate) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.techGreen)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reactivar", color = colors.techGreen)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkerFormDialog(
    editingWorker: WorkerEntity?,
    periodYear: Int,
    periodMonth: Int,
    defaultClassification: CompanyClassification,
    defaultActivity: EconomicActivity,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    var fullName by remember(editingWorker) { mutableStateOf(editingWorker?.fullName ?: "") }
    var documentId by remember(editingWorker) { mutableStateOf(editingWorker?.documentId ?: "") }
    var hireDateRaw by remember(editingWorker) {
        mutableStateOf(editingWorker?.hireDateIso ?: NuvoraDate.today().toIsoString())
    }
    var basicSalaryRaw by remember(editingWorker) { mutableStateOf(editingWorker?.basicSalary ?: "") }
    var workerType by remember(editingWorker) {
        mutableStateOf(
            WorkerType.entries.firstOrNull { it.name == editingWorker?.workerType } ?: WorkerType.EMPLEADO
        )
    }
    var classification by remember(editingWorker) {
        mutableStateOf(
            CompanyClassification.entries.firstOrNull { it.name == editingWorker?.companyClassification }
                ?: defaultClassification
        )
    }
    var activity by remember(editingWorker) {
        mutableStateOf(
            EconomicActivity.entries.firstOrNull { it.name == editingWorker?.economicActivity }
                ?: defaultActivity
        )
    }
    var shiftType by remember(editingWorker) {
        mutableStateOf(
            WorkShiftType.entries.firstOrNull { it.name == editingWorker?.workShiftType }
                ?: WorkShiftType.DIURNA_ORDINARIA
        )
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val parsedDatePreview = remember(hireDateRaw) { NuvoraDate.parseFlexibleOrNull(hireDateRaw) }
    val previewYears = remember(parsedDatePreview, periodYear, periodMonth) {
        parsedDatePreview?.completedYearsUntil(NuvoraDate.endOfMonth(periodYear, periodMonth))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingWorker == null) "Registrar trabajador" else "Editar trabajador",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NuvoraTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMessage = null },
                    label = "Nombre completo",
                    placeholder = "Ej. María Fernanda Quispe Mamani",
                    testTag = "worker_name_input"
                )
                NuvoraTextField(
                    value = documentId,
                    onValueChange = { documentId = it; errorMessage = null },
                    label = "Número de identificación (CI)",
                    placeholder = "Ej. 6842910 LP",
                    testTag = "worker_ci_input"
                )
                NuvoraTextField(
                    value = hireDateRaw,
                    onValueChange = { hireDateRaw = it; errorMessage = null },
                    label = "Fecha de ingreso (AAAA-MM-DD)",
                    placeholder = "2024-03-01",
                    supportingText = if (previewYears != null) {
                        "Antigüedad estimada en $periodYear: $previewYears años (${MoneyFormatter.formatDecimal(BolivianLaborRules.seniorityBonusPercentage(previewYears))}%)"
                    } else {
                        "Formato válido: AAAA-MM-DD o DD/MM/AAAA"
                    },
                    testTag = "worker_hire_date_input"
                )
                NuvoraTextField(
                    value = basicSalaryRaw,
                    onValueChange = { basicSalaryRaw = it; errorMessage = null },
                    label = "Haber básico mensual (Bs)",
                    placeholder = "Ej. 5000.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    testTag = "worker_salary_input"
                )

                EnumSelectorDropdown(
                    label = "Tipo de trabajador",
                    selectedLabel = workerType.label,
                    options = WorkerType.entries,
                    labelOf = { it.label },
                    onSelected = { workerType = it }
                )
                EnumSelectorDropdown(
                    label = "Clasificación empresarial (Bono Antig.)",
                    selectedLabel = classification.label,
                    options = CompanyClassification.entries,
                    labelOf = { it.label },
                    onSelected = { classification = it }
                )
                EnumSelectorDropdown(
                    label = "Actividad económica",
                    selectedLabel = activity.label,
                    options = EconomicActivity.entries,
                    labelOf = { it.label },
                    onSelected = { activity = it }
                )
                EnumSelectorDropdown(
                    label = "Tipo de jornada",
                    selectedLabel = shiftType.label,
                    options = WorkShiftType.entries,
                    labelOf = { it.label },
                    onSelected = { shiftType = it }
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error
                    )
                }
            }
        },
        confirmButton = {
            NuvoraPrimaryButton(
                text = "Guardar",
                onClick = {
                    onSave(
                        editingWorker?.id,
                        fullName,
                        documentId,
                        hireDateRaw,
                        basicSalaryRaw,
                        workerType,
                        classification,
                        activity,
                        shiftType,
                        { onDismiss() },
                        { msg -> errorMessage = msg }
                    )
                },
                testTag = "worker_save_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> EnumSelectorDropdown(
    label: String,
    selectedLabel: String,
    options: List<T>,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(labelOf(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
