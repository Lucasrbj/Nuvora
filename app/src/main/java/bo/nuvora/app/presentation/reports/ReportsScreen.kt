package bo.nuvora.app.presentation.reports

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraEmptyState
import bo.nuvora.app.core.designsystem.NuvoraMoneyCardStyle
import bo.nuvora.app.core.designsystem.NuvoraMoneyInlineStyle
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraSecondaryButton
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import bo.nuvora.app.core.designsystem.PeriodStatusBadge
import bo.nuvora.app.core.designsystem.SectionHeader
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.exports.PdfReportGenerator
import bo.nuvora.app.data.exports.PeriodReportPayload
import bo.nuvora.app.data.exports.XlsxWorkbookWriter
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.presentation.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.math.BigDecimal

@Composable
fun ReportsScreen(
    uiState: MainUiState,
    onSelectMonthAndOpenPayroll: (Int) -> Unit,
    onExportPdf: (OutputStream, Int, Int?) -> Unit,
    onExportXlsx: (OutputStream, Int, Int?) -> Unit,
    onBuildPayload: suspend (Int, Int?) -> PeriodReportPayload,
    onFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val year = uiState.preferences.selectedYear
    val month = uiState.preferences.selectedMonth
    var exportAnnualScope by remember { mutableStateOf(false) }

    val targetMonth: Int? = if (exportAnnualScope) null else month
    val fileSlug = if (exportAnnualScope) "anual_$year" else "${BolivianMonths.nameOf(month).lowercase()}_$year"

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                onExportPdf(out, year, targetMonth)
            } else {
                onFeedback("No se pudo abrir el destino para guardar el PDF.")
            }
        }
    }

    val xlsxCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val out = context.contentResolver.openOutputStream(uri)
            if (out != null) {
                onExportXlsx(out, year, targetMonth)
            } else {
                onFeedback("No se pudo abrir el destino para guardar el archivo Excel.")
            }
        }
    }

    fun shareFile(isPdf: Boolean) {
        scope.launch {
            runCatching {
                val payload = onBuildPayload(year, targetMonth)
                val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
                val ext = if (isPdf) "pdf" else "xlsx"
                val mime = if (isPdf) "application/pdf" else "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                val outFile = File(exportDir, "nuvora_planilla_${fileSlug}.$ext")
                withContext(Dispatchers.IO) {
                    outFile.outputStream().use { stream ->
                        if (isPdf) PdfReportGenerator.writePeriodPdf(payload, stream)
                        else XlsxWorkbookWriter.writePeriodWorkbook(payload, stream)
                    }
                }
                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Compartir reporte Nuvora"))
            }.onFailure {
                onFeedback("No se pudo compartir el archivo: ${it.message}")
            }
        }
    }

    // Annual accumulations from real saved entries only (excludes SIN_REGISTRO months)
    val processedPeriodIds = remember(uiState.periods) {
        uiState.periods.filter { it.status != PeriodStatus.SIN_REGISTRO.name }.map { it.id }.toSet()
    }
    val processedPeriodsCount = remember(uiState.periods, uiState.yearEntries) {
        uiState.yearEntries.map { it.periodId }.distinct().count { it in processedPeriodIds }
    }
    val annualGanado = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.totalGanado)) }
    }
    val annualRetenciones = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.totalLaborDeductions)) }
    }
    val annualLiquido = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.netPayable)) }
    }
    val annualPatronales = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.employerChargesTotal)) }
    }
    val annualProvisiones = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.provisionsTotal)) }
    }
    val annualCostoEmpresa = remember(uiState.yearEntries) {
        uiState.yearEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.totalEmployerCost)) }
    }

    val entriesByPeriodId = remember(uiState.yearEntries) {
        uiState.yearEntries.groupBy { it.periodId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Export Panel
        item {
            NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Exportación de documentos",
                        subtitle = "Archivos reales PDF y Excel (.xlsx) sin permisos de almacenamiento amplio"
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !exportAnnualScope,
                            onClick = { exportAnnualScope = false },
                            label = { Text("${BolivianMonths.nameOf(month)} $year") }
                        )
                        FilterChip(
                            selected = exportAnnualScope,
                            onClick = { exportAnnualScope = true },
                            label = { Text("Resumen anual $year") }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NuvoraPrimaryButton(
                            text = "Guardar PDF",
                            icon = Icons.Outlined.PictureAsPdf,
                            onClick = { pdfCreateLauncher.launch("nuvora_planilla_${fileSlug}.pdf") },
                            modifier = Modifier.weight(1f),
                            testTag = "export_pdf_button"
                        )
                        NuvoraPrimaryButton(
                            text = "Guardar XLSX",
                            icon = Icons.Outlined.TableChart,
                            onClick = { xlsxCreateLauncher.launch("nuvora_planilla_${fileSlug}.xlsx") },
                            modifier = Modifier.weight(1f),
                            testTag = "export_xlsx_button"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NuvoraSecondaryButton(
                            text = "Compartir PDF",
                            icon = Icons.Outlined.Share,
                            onClick = { shareFile(isPdf = true) },
                            modifier = Modifier.weight(1f)
                        )
                        NuvoraSecondaryButton(
                            text = "Compartir XLSX",
                            icon = Icons.Outlined.Share,
                            onClick = { shareFile(isPdf = false) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Annual Accumulated Summary
        item {
            SectionHeader(
                title = "Resumen anual — Gestión $year",
                subtitle = "$processedPeriodsCount de 12 períodos procesados (meses sin planilla no se contabilizan)"
            )
            if (uiState.yearEntries.isEmpty()) {
                NuvoraEmptyState(
                    icon = Icons.Outlined.Description,
                    title = "Sin acumulados reales en $year",
                    message = "Los meses sin planillas registradas no se contabilizan como resultados reales."
                )
            } else {
                NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnnualSummaryRow("Total ganado acumulado", MoneyFormatter.formatBs(annualGanado), colors.textPrimary)
                        AnnualSummaryRow("Retenciones laborales", MoneyFormatter.formatBs(annualRetenciones), colors.warning)
                        AnnualSummaryRow("Líquido pagable acumulado", MoneyFormatter.formatBs(annualLiquido), colors.success)
                        AnnualSummaryRow("Cargas patronales", MoneyFormatter.formatBs(annualPatronales), colors.techGreen)
                        AnnualSummaryRow("Provisiones (Ag. + Ind.)", MoneyFormatter.formatBs(annualProvisiones), colors.cyanAccent)
                        AnnualSummaryRow("Costo total empresa anual", MoneyFormatter.formatBs(annualCostoEmpresa), colors.primaryAction, bold = true)
                    }
                }
            }
        }

        // 12 Monthly Periods List
        item {
            SectionHeader(
                title = "Gestión anual — 12 períodos ($year)",
                subtitle = "Toque un mes para revisar o procesar su planilla"
            )
        }

        items(uiState.periods, key = { it.id }) { period ->
            val pStatus = PeriodStatus.entries.firstOrNull { it.name == period.status } ?: PeriodStatus.SIN_REGISTRO
            val pEntries = entriesByPeriodId[period.id].orEmpty()
            val pCost = pEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.totalEmployerCost)) }
            val pNet = pEntries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.netPayable)) }

            NuvoraCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSelectMonthAndOpenPayroll(period.month) },
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = BolivianMonths.nameOf(period.month),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        if (pEntries.isEmpty()) {
                            Text(
                                text = "Sin registros procesados",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        } else {
                            Text(
                                text = "${pEntries.size} trab. • Líquido: ${MoneyFormatter.formatBs(pNet)} • Costo: ${MoneyFormatter.formatBs(pCost)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    PeriodStatusBadge(status = pStatus)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@Composable
private fun AnnualSummaryRow(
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
