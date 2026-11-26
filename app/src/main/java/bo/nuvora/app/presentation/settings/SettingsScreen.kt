package bo.nuvora.app.presentation.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.core.designsystem.ConfirmActionDialog
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraSecondaryButton
import bo.nuvora.app.core.designsystem.NuvoraTextField
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.SectionHeader
import bo.nuvora.app.core.designsystem.ThemeMode
import bo.nuvora.app.core.designsystem.ValidationBadge
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.core.security.PinKeystoreHelper
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.PayrollRuleConfig
import bo.nuvora.app.domain.rules.BolivianLaborRules
import bo.nuvora.app.presentation.MainUiState
import bo.nuvora.app.presentation.workers.EnumSelectorDropdown
import java.io.InputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onSetThemeMode: (ThemeMode) -> Unit,
    onUpdateCompanyAndYear: (Int, String, CompanyClassification, EconomicActivity) -> Unit,
    onCloseManagementYear: (Int) -> Unit,
    onUpdateRuleParameter: (String, String, String, String, String, Boolean?) -> Unit,
    onConfigurePin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onSetBiometric: (Boolean) -> Unit,
    onSetInactivityTimeout: (Int) -> Unit,
    onExportEncryptedBackup: (OutputStream, String) -> Unit,
    onRestoreEncryptedBackup: (InputStream, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val colors = NuvoraThemeTokens.colors
    val context = LocalContext.current

    var companyName by remember(uiState.activeManagement) {
        mutableStateOf(uiState.activeManagement?.companyName ?: "Mi Empresa Bolivia")
    }
    var yearStr by remember(uiState.preferences.selectedYear) {
        mutableStateOf(uiState.preferences.selectedYear.toString())
    }
    var classification by remember(uiState.activeManagement) {
        mutableStateOf(
            CompanyClassification.entries.firstOrNull {
                it.name == uiState.activeManagement?.companyClassification
            } ?: CompanyClassification.GENERAL
        )
    }
    var activity by remember(uiState.activeManagement) {
        mutableStateOf(
            EconomicActivity.entries.firstOrNull {
                it.name == uiState.activeManagement?.economicActivity
            } ?: EconomicActivity.COMERCIO_SERVICIOS
        )
    }

    var editingParamCode by remember { mutableStateOf<String?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var backupPasswordDialogMode by remember { mutableStateOf<String?>(null) } // "EXPORT" or "RESTORE"
    var pendingBackupPassword by rememberSaveable { mutableStateOf("") }
    var showCloseManagementConfirm by remember { mutableStateOf<Int?>(null) }
    var showExtendedRules by remember { mutableStateOf(false) }
    var showAllRuleVersions by remember { mutableStateOf(false) }
    var showFullAuditDialog by remember { mutableStateOf(false) }

    val isCurrentManagementClosed = uiState.activeManagement?.isClosed == true
    val dateFormatter = remember {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-BO"))
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null && pendingBackupPassword.length >= 6) {
            context.contentResolver.openOutputStream(uri)?.let { out ->
                onExportEncryptedBackup(out, pendingBackupPassword)
            }
        }
        pendingBackupPassword = ""
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && pendingBackupPassword.length >= 6) {
            context.contentResolver.openInputStream(uri)?.let { inp ->
                onRestoreEncryptedBackup(inp, pendingBackupPassword)
            }
        }
        pendingBackupPassword = ""
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("Configuración y normativa", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.card)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Apariencia
            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Apariencia", subtitle = "Paleta oficial Nuvora")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.preferences.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Gestión Anual y Empresa
            item {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Gestión anual y empresa",
                            subtitle = "Una gestión anual activa a la vez (12 períodos)"
                        )
                        NuvoraTextField(
                            value = companyName,
                            onValueChange = { companyName = it },
                            label = "Razón social / Nombre de la empresa"
                        )
                        NuvoraTextField(
                            value = yearStr,
                            onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) yearStr = it },
                            label = "Gestión anual",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        EnumSelectorDropdown(
                            label = "Clasificación empresarial",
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
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NuvoraPrimaryButton(
                                text = "Guardar gestión",
                                onClick = {
                                    val yr = yearStr.toIntOrNull() ?: 2026
                                    onUpdateCompanyAndYear(yr, companyName, classification, activity)
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "settings_save_management_button"
                            )
                            NuvoraSecondaryButton(
                                text = if (isCurrentManagementClosed) "Gestión cerrada" else "Cerrar gestión",
                                enabled = !isCurrentManagementClosed,
                                onClick = {
                                    val yr = yearStr.toIntOrNull() ?: uiState.preferences.selectedYear
                                    showCloseManagementConfirm = yr
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "settings_close_management_button"
                            )
                        }
                    }
                }
            }

            // 3. Parámetros Normativos Versionados
            item {
                SectionHeader(
                    title = "Parámetros legales (Reglas v${uiState.activeRules.version})",
                    subtitle = "Cada modificación guarda valor anterior, fecha, vigencia y fuente"
                )
            }

            item {
                val rules = uiState.activeRules
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditableParameterRow(
                            title = "Salario Mínimo Nacional (R.M. 088/26)",
                            value = "${MoneyFormatter.formatBs(rules.smnAmount)} (3 SMN: ${MoneyFormatter.formatBs(rules.threeSmnAmount)})",
                            onEdit = { editingParamCode = BolivianLaborRules.PARAM_SMN }
                        )
                        EditableParameterRow(
                            title = "SIP — Cotización mensual (Ley 065)",
                            value = "${MoneyFormatter.formatDecimal(rules.sipCotizacionPct)}% (Total SIP: ${MoneyFormatter.formatDecimal(rules.totalSipPct)}%)",
                            onEdit = { editingParamCode = BolivianLaborRules.PARAM_SIP_COTIZACION }
                        )
                        EditableParameterRow(
                            title = "RC-IVA — Alícuota (SIN)",
                            value = "${MoneyFormatter.formatDecimal(rules.rcIvaRatePct)}% (Mín. 2 SMN / Créd. 1 SMN)",
                            onEdit = { editingParamCode = BolivianLaborRules.PARAM_RCIVA_TASA }
                        )
                        EditableParameterRow(
                            title = "Carga patronal — Seguro Corto Plazo",
                            value = "${MoneyFormatter.formatDecimal(rules.employerCnsPct)}% (Total ref.: ${MoneyFormatter.formatDecimal(rules.totalOrdinaryEmployerChargesPct)}%)",
                            onEdit = { editingParamCode = BolivianLaborRules.PARAM_PATRONAL_CNS }
                        )
                        EditableParameterRow(
                            title = "Carga patronal — Aporte Solidario",
                            value = "${MoneyFormatter.formatDecimal(rules.employerSolidarioPatronalPct)}%",
                            onEdit = { editingParamCode = BolivianLaborRules.PARAM_PATRONAL_SOLIDARIO }
                        )

                        if (showExtendedRules) {
                            EditableParameterRow(
                                title = "SIP — Prima riesgo común",
                                value = "${MoneyFormatter.formatDecimal(rules.sipRiesgoComunPct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_SIP_RIESGO_COMUN }
                            )
                            EditableParameterRow(
                                title = "SIP — Aporte solidario asegurado",
                                value = "${MoneyFormatter.formatDecimal(rules.sipSolidarioAseguradoPct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_SIP_SOLIDARIO }
                            )
                            EditableParameterRow(
                                title = "SIP — Comisión Gestora Pública",
                                value = "${MoneyFormatter.formatDecimal(rules.sipComisionPct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_SIP_COMISION }
                            )
                            EditableParameterRow(
                                title = "ANS — Tramo > Bs 13.000",
                                value = "${MoneyFormatter.formatDecimal(rules.ansBracket1Pct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_ANS_T1 }
                            )
                            EditableParameterRow(
                                title = "ANS — Tramo > Bs 25.000",
                                value = "${MoneyFormatter.formatDecimal(rules.ansBracket2Pct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_ANS_T2 }
                            )
                            EditableParameterRow(
                                title = "ANS — Tramo > Bs 35.000",
                                value = "${MoneyFormatter.formatDecimal(rules.ansBracket3Pct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_ANS_T3 }
                            )
                            EditableParameterRow(
                                title = "Carga patronal — Riesgo profesional",
                                value = "${MoneyFormatter.formatDecimal(rules.employerRiesgoProfesionalPct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_PATRONAL_RIESGO }
                            )
                            EditableParameterRow(
                                title = "Carga patronal — Provivienda",
                                value = "${MoneyFormatter.formatDecimal(rules.employerProviviendaPct)}%",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_PATRONAL_PROVIVIENDA }
                            )
                            EditableParameterRow(
                                title = "Horas extras diurnas — Multiplicador",
                                value = "×${MoneyFormatter.formatDecimal(rules.overtimeDayMultiplier)} (Art. 55 LGT)",
                                onEdit = { editingParamCode = BolivianLaborRules.PARAM_HORAS_EXTRAS_DIURNAS }
                            )
                            Text(
                                text = "Escala Bono de Antigüedad (D.S. 21060): 2–4a 5%, 5–7a 11%, 8–10a 18%, 11–14a 26%, 15–19a 34%, 20–24a 42%, 25+a 50%. Provisiones mensuales: Aguinaldo 1/12 (8,33%) + Indemnización 1/12 (8,33%).",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }

                        TextButton(
                            onClick = { showExtendedRules = !showExtendedRules },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Icon(
                                imageVector = if (showExtendedRules) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null
                            )
                            Text(if (showExtendedRules) "Ocultar detalle de tasas" else "Ver todas las tasas (SIP, ANS, Cargas, Extras)")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Aporte Minero-Metalúrgico (2,00%)", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text("Solo aplica en actividad Minería y Metalurgia", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Switch(
                                checked = rules.enableMiningExtraForMiningActivity,
                                onCheckedChange = { checked ->
                                    onUpdateRuleParameter(
                                        BolivianLaborRules.PARAM_PATRONAL_MINERO,
                                        "",
                                        "Ley 065 Art. 87 inc. d",
                                        "Configuración sectorial",
                                        NuvoraDate.today().toIsoString(),
                                        checked
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 4. Seguridad y Respaldos Cifrados
            item {
                val keystoreAvailable = remember { PinKeystoreHelper.isAndroidKeystoreAvailable() }
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.techGreen)
                            Text("Seguridad y protección de datos", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                        }

                        Text(
                            text = "La base de datos Room/SQLite está protegida por el almacenamiento privado del dispositivo (copia automática en la nube desactivada). No se afirma cifrado SQLCipher sobre el archivo SQLite local; las credenciales de PIN usan Android Keystore (${if (keystoreAvailable) "activo" else "modo compatible"}) y los respaldos manuales se cifran con PBKDF2-SHA256 + AES-256-GCM.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Bloqueo por PIN", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text(
                                    text = if (uiState.preferences.pinEnabled) "PIN activo" else "Desactivado",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (uiState.preferences.pinEnabled) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { showPinDialog = true }) { Text("Cambiar") }
                                    TextButton(onClick = onDisablePin) { Text("Desactivar", color = colors.error) }
                                }
                            } else {
                                NuvoraSecondaryButton(
                                    text = "Configurar PIN",
                                    icon = Icons.Outlined.Lock,
                                    onClick = { showPinDialog = true }
                                )
                            }
                        }

                        if (uiState.preferences.pinEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Autenticación biométrica", style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    Text("Huella o biometría del dispositivo", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                                Switch(
                                    checked = uiState.preferences.biometricEnabled,
                                    onCheckedChange = onSetBiometric
                                )
                            }

                            Text("Bloqueo por inactividad", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(60 to "1 min", 120 to "2 min", 300 to "5 min", 0 to "Nunca").forEach { (sec, lbl) ->
                                    FilterChip(
                                        selected = uiState.preferences.inactivityTimeoutSeconds == sec,
                                        onClick = { onSetInactivityTimeout(sec) },
                                        label = { Text(lbl) }
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NuvoraPrimaryButton(
                                text = "Respaldar cifrado",
                                icon = Icons.Outlined.Backup,
                                onClick = { backupPasswordDialogMode = "EXPORT" },
                                modifier = Modifier.weight(1f),
                                testTag = "settings_export_backup"
                            )
                            NuvoraSecondaryButton(
                                text = "Restaurar",
                                icon = Icons.Outlined.Restore,
                                onClick = { backupPasswordDialogMode = "RESTORE" },
                                modifier = Modifier.weight(1f),
                                testTag = "settings_restore_backup"
                            )
                        }

                        NuvoraSecondaryButton(
                            text = "Ver bitácora de auditoría (${uiState.auditEvents.size})",
                            icon = Icons.Outlined.History,
                            onClick = { showFullAuditDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "settings_audit_log_button"
                        )
                    }
                }
            }

            // 5. Historial de Parámetros
            item {
                SectionHeader(
                    title = "Historial de parámetros normativos",
                    subtitle = "${uiState.ruleVersions.size} registro(s) versionado(s)"
                )
            }

            val visibleRuleVersions = if (showAllRuleVersions) {
                uiState.ruleVersions
            } else {
                uiState.ruleVersions.take(10)
            }

            items(visibleRuleVersions, key = { it.id }) { rv ->
                RuleVersionHistoryCard(rv, dateFormatter)
            }

            if (uiState.ruleVersions.size > 10) {
                item {
                    TextButton(
                        onClick = { showAllRuleVersions = !showAllRuleVersions },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (showAllRuleVersions) {
                                "Mostrar últimos 10 registros"
                            } else {
                                "Ver historial completo (${uiState.ruleVersions.size})"
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    showCloseManagementConfirm?.let { yearToClose ->
        ConfirmActionDialog(
            title = "Cerrar gestión $yearToClose",
            message = "¿Desea cerrar formalmente la gestión $yearToClose? Todos los períodos calculados quedarán bloqueados contra ediciones accidentales.",
            confirmText = "Cerrar gestión",
            isDestructive = true,
            onConfirm = {
                onCloseManagementYear(yearToClose)
                showCloseManagementConfirm = null
            },
            onDismiss = { showCloseManagementConfirm = null }
        )
    }

    editingParamCode?.let { code ->
        EditRuleParameterDialog(
            parameterCode = code,
            activeRules = uiState.activeRules,
            onDismiss = { editingParamCode = null },
            onSave = { newValue, source, article, effectiveDate ->
                onUpdateRuleParameter(code, newValue, source, article, effectiveDate, null)
                editingParamCode = null
            }
        )
    }

    if (showPinDialog) {
        ConfigurePinDialog(
            onDismiss = { showPinDialog = false },
            onSavePin = { pin ->
                onConfigurePin(pin)
                showPinDialog = false
            }
        )
    }

    if (showFullAuditDialog) {
        AuditLogDialog(
            events = uiState.auditEvents,
            dateFormatter = dateFormatter,
            onDismiss = { showFullAuditDialog = false }
        )
    }

    backupPasswordDialogMode?.let { mode ->
        BackupPasswordDialog(
            isExport = mode == "EXPORT",
            onDismiss = { backupPasswordDialogMode = null },
            onProceed = { password ->
                pendingBackupPassword = password
                backupPasswordDialogMode = null
                if (mode == "EXPORT") {
                    exportBackupLauncher.launch("nuvora_respaldo_${NuvoraDate.today().toIsoString()}.nuvorabak")
                } else {
                    restoreBackupLauncher.launch(arrayOf("*/*"))
                }
            }
        )
    }
}

@Composable
private fun EditableParameterRow(
    title: String,
    value: String,
    onEdit: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
            Text(value, style = MaterialTheme.typography.labelMedium, color = colors.techGreen)
        }
        IconButton(onClick = onEdit) {
            Icon(Icons.Outlined.Edit, contentDescription = "Editar parámetro", tint = colors.primaryAction)
        }
    }
}

@Composable
private fun RuleVersionHistoryCard(
    rv: RuleVersionEntity,
    dateFormatter: SimpleDateFormat
) {
    val colors = NuvoraThemeTokens.colors
    val dateStr = dateFormatter.format(Date(rv.changedAt))
    val status = LegalValidationStatus.entries.firstOrNull { it.name == rv.validationStatus } ?: LegalValidationStatus.VERIFICADO

    NuvoraCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "v${rv.version} • ${rv.parameterName}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                ValidationBadge(status = status)
            }
            Text(
                text = if (rv.previousValue != null) "Anterior: ${rv.previousValue} -> Nuevo: ${rv.newValue}" else "Valor inicial: ${rv.newValue}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.primaryAction
            )
            Text(
                text = "Fuente: ${rv.normativeSource} (${rv.normativeArticle})",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                text = "Vigencia: ${rv.effectiveDate} • Registrado: $dateStr (${rv.changedBy})",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
private fun AuditLogDialog(
    events: List<AuditEventEntity>,
    dateFormatter: SimpleDateFormat,
    onDismiss: () -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bitácora de auditoría (${events.size})", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (events.isEmpty()) {
                Text("No hay eventos registrados aún.", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    events.forEach { ev ->
                        NuvoraCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = ev.summary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = ev.details,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${dateFormatter.format(Date(ev.timestamp))} • ${ev.actor}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.techGreen
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun EditRuleParameterDialog(
    parameterCode: String,
    activeRules: PayrollRuleConfig,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    val initialValue = remember(parameterCode, activeRules) {
        when (parameterCode) {
            BolivianLaborRules.PARAM_SMN -> activeRules.smnAmount.toPlainString()
            BolivianLaborRules.PARAM_SIP_COTIZACION -> activeRules.sipCotizacionPct.toPlainString()
            BolivianLaborRules.PARAM_SIP_RIESGO_COMUN -> activeRules.sipRiesgoComunPct.toPlainString()
            BolivianLaborRules.PARAM_SIP_SOLIDARIO -> activeRules.sipSolidarioAseguradoPct.toPlainString()
            BolivianLaborRules.PARAM_SIP_COMISION -> activeRules.sipComisionPct.toPlainString()
            BolivianLaborRules.PARAM_ANS_T1 -> activeRules.ansBracket1Pct.toPlainString()
            BolivianLaborRules.PARAM_ANS_T2 -> activeRules.ansBracket2Pct.toPlainString()
            BolivianLaborRules.PARAM_ANS_T3 -> activeRules.ansBracket3Pct.toPlainString()
            BolivianLaborRules.PARAM_RCIVA_TASA -> activeRules.rcIvaRatePct.toPlainString()
            BolivianLaborRules.PARAM_PATRONAL_CNS -> activeRules.employerCnsPct.toPlainString()
            BolivianLaborRules.PARAM_PATRONAL_RIESGO -> activeRules.employerRiesgoProfesionalPct.toPlainString()
            BolivianLaborRules.PARAM_PATRONAL_PROVIVIENDA -> activeRules.employerProviviendaPct.toPlainString()
            BolivianLaborRules.PARAM_PATRONAL_SOLIDARIO -> activeRules.employerSolidarioPatronalPct.toPlainString()
            BolivianLaborRules.PARAM_HORAS_EXTRAS_DIURNAS -> activeRules.overtimeDayMultiplier.toPlainString()
            else -> ""
        }
    }
    var valueStr by remember(parameterCode) { mutableStateOf(initialValue) }
    var sourceStr by remember(parameterCode) { mutableStateOf("") }
    var articleStr by remember(parameterCode) { mutableStateOf("") }
    var effectiveDateStr by remember(parameterCode) { mutableStateOf(NuvoraDate.today().toIsoString()) }
    var error by remember { mutableStateOf<String?>(null) }

    val valueLabel = when (parameterCode) {
        BolivianLaborRules.PARAM_SMN -> "Nuevo importe (Bs)"
        BolivianLaborRules.PARAM_HORAS_EXTRAS_DIURNAS -> "Factor multiplicador (ej. 2.00)"
        else -> "Nuevo porcentaje (%)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modificar parámetro", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Código: $parameterCode",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                NuvoraTextField(
                    value = valueStr,
                    onValueChange = { valueStr = it; error = null },
                    label = valueLabel,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                NuvoraTextField(
                    value = sourceStr,
                    onValueChange = { sourceStr = it; error = null },
                    label = "Fuente normativa (obligatorio)",
                    placeholder = "Ej. Resolución Ministerial / Gaceta Oficial"
                )
                NuvoraTextField(
                    value = articleStr,
                    onValueChange = { articleStr = it },
                    label = "Norma / Artículo",
                    placeholder = "Ej. Art. 1"
                )
                NuvoraTextField(
                    value = effectiveDateStr,
                    onValueChange = { effectiveDateStr = it },
                    label = "Fecha de vigencia (AAAA-MM-DD)"
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = colors.error)
                }
            }
        },
        confirmButton = {
            NuvoraPrimaryButton(
                text = "Guardar versión",
                onClick = {
                    val parsed = MoneyFormatter.parseInput(valueStr)
                    if (parsed == null || parsed < BigDecimal.ZERO) {
                        error = "Ingrese un valor numérico válido no negativo."
                    } else if (sourceStr.isBlank()) {
                        error = "Debe indicar la fuente normativa."
                    } else {
                        onSave(valueStr, sourceStr, articleStr, effectiveDateStr)
                    }
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun ConfigurePinDialog(
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar PIN de acceso", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NuvoraTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin1 = it; error = null },
                    label = "PIN (4 a 8 dígitos)",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                NuvoraTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin2 = it; error = null },
                    label = "Confirmar PIN",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = colors.error)
                }
            }
        },
        confirmButton = {
            NuvoraPrimaryButton(
                text = "Activar PIN",
                onClick = {
                    when {
                        pin1.length < 4 -> error = "El PIN debe tener al menos 4 dígitos."
                        pin1 != pin2 -> error = "Los PIN ingresados no coinciden."
                        else -> onSavePin(pin1)
                    }
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun BackupPasswordDialog(
    isExport: Boolean,
    onDismiss: () -> Unit,
    onProceed: (String) -> Unit
) {
    val colors = NuvoraThemeTokens.colors
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isExport) "Cifrar respaldo manual" else "Restaurar respaldo cifrado",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isExport) {
                        "Ingrese una contraseña de al menos 6 caracteres para cifrar el archivo con AES-256-GCM."
                    } else {
                        "Ingrese la contraseña del archivo .nuvorabak. Esta acción reemplazará los datos actuales tras validar el archivo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                NuvoraTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = "Contraseña de respaldo",
                    visualTransformation = PasswordVisualTransformation()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.labelSmall, color = colors.error)
                }
            }
        },
        confirmButton = {
            NuvoraPrimaryButton(
                text = if (isExport) "Elegir ubicación" else "Seleccionar archivo",
                onClick = {
                    if (password.length < 6) {
                        error = "La contraseña debe tener al menos 6 caracteres."
                    } else {
                        onProceed(password)
                    }
                }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
