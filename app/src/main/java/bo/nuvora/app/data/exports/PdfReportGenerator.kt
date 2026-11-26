package bo.nuvora.app.data.exports

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.core.money.MoneyFormatter
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.repositories.PeriodEntryWithWorker
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PeriodReportPayload(
    val companyName: String,
    val managementYear: Int,
    val periodMonth: Int?,
    val periodStatusLabel: String,
    val entries: List<PeriodEntryWithWorker>,
    val linesByEntryId: Map<Long, List<PayrollLineEntity>>
)

object PdfReportGenerator {

    private const val PAGE_WIDTH = 595 // A4 portrait points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun writePeriodPdf(payload: PeriodReportPayload, outputStream: OutputStream) {
        val renderedWithNative = try {
            writeWithAndroidPdfDocument(payload, outputStream)
            true
        } catch (_: Throwable) {
            false
        }
        if (!renderedWithNative) {
            writeWithPurePdf14(payload, outputStream)
        }
    }

    private fun writeWithAndroidPdfDocument(payload: PeriodReportPayload, outputStream: OutputStream) {
        val document = PdfDocument()
        try {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#17324D")
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#17324D")
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#172434")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#172434")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#17324D")
            }
            val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DFE7EE")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F4F7FA")
            }

            var pageNumber = 1
            var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            var canvas = page.canvas
            var y = drawHeader(canvas, payload, titlePaint, subtitlePaint)

            fun nextPage() {
                drawFooter(canvas, pageNumber, subtitlePaint)
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                y = MARGIN + 12f
            }

            val totalGanado = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.totalGanado)) }
            val totalRetenciones = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.totalLaborDeductions)) }
            val totalLiquido = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.netPayable)) }
            val totalPatronal = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.employerChargesTotal)) }
            val totalProvisiones = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.provisionsTotal)) }
            val totalCostoEmpresa = payload.entries.fold(BigDecimal.ZERO) { acc, item -> acc.add(BigDecimal(item.entry.totalEmployerCost)) }

            val summaryRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 78f)
            canvas.drawRoundRect(summaryRect, 8f, 8f, cardBgPaint)
            canvas.drawRoundRect(summaryRect, 8f, 8f, borderPaint)

            canvas.drawText("Resumen Consolidado (${payload.entries.size} trabajador(es))", MARGIN + 12f, y + 18f, sectionPaint)
            canvas.drawText("Total Ganado: ${MoneyFormatter.formatBs(totalGanado)}", MARGIN + 12f, y + 36f, bodyPaint)
            canvas.drawText("Retenciones Lab.: ${MoneyFormatter.formatBs(totalRetenciones)}", MARGIN + 210f, y + 36f, bodyPaint)
            canvas.drawText("Líquido Pagable: ${MoneyFormatter.formatBs(totalLiquido)}", MARGIN + 385f, y + 36f, bodyBoldPaint)
            canvas.drawText("Cargas Patronales: ${MoneyFormatter.formatBs(totalPatronal)}", MARGIN + 12f, y + 54f, bodyPaint)
            canvas.drawText("Provisiones: ${MoneyFormatter.formatBs(totalProvisiones)}", MARGIN + 210f, y + 54f, bodyPaint)
            canvas.drawText("Costo Empresa: ${MoneyFormatter.formatBs(totalCostoEmpresa)}", MARGIN + 385f, y + 54f, bodyBoldPaint)
            y += 94f

            val tableTopRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 22f)
            canvas.drawRect(tableTopRect, headerBgPaint)
            canvas.drawText("Trabajador / CI", MARGIN + 6f, y + 14f, headerTextPaint)
            canvas.drawText("Total Ganado", MARGIN + 190f, y + 14f, headerTextPaint)
            canvas.drawText("Retenciones", MARGIN + 275f, y + 14f, headerTextPaint)
            canvas.drawText("Líquido", MARGIN + 358f, y + 14f, headerTextPaint)
            canvas.drawText("Costo Emp.", MARGIN + 440f, y + 14f, headerTextPaint)
            y += 26f

            if (payload.entries.isEmpty()) {
                canvas.drawText("Sin registros procesados para este período.", MARGIN + 6f, y + 14f, subtitlePaint)
                y += 24f
            } else {
                payload.entries.forEach { item ->
                    if (y > PAGE_HEIGHT - 120f) nextPage()
                    val nameTrimmed = if (item.worker.fullName.length > 26) {
                        item.worker.fullName.take(25) + "…"
                    } else item.worker.fullName

                    canvas.drawText("$nameTrimmed (${item.worker.documentId})", MARGIN + 6f, y + 12f, bodyBoldPaint)
                    canvas.drawText(MoneyFormatter.formatBs(BigDecimal(item.entry.totalGanado)), MARGIN + 190f, y + 12f, bodyPaint)
                    canvas.drawText(MoneyFormatter.formatBs(BigDecimal(item.entry.totalLaborDeductions)), MARGIN + 275f, y + 12f, bodyPaint)
                    canvas.drawText(MoneyFormatter.formatBs(BigDecimal(item.entry.netPayable)), MARGIN + 358f, y + 12f, bodyPaint)
                    canvas.drawText(MoneyFormatter.formatBs(BigDecimal(item.entry.totalEmployerCost)), MARGIN + 440f, y + 12f, bodyPaint)
                    y += 18f
                    canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, borderPaint)
                    y += 4f
                }
            }

            if (payload.entries.isNotEmpty()) {
                y += 14f
                if (y > PAGE_HEIGHT - 140f) nextPage()
                canvas.drawText("Detalle de Conceptos y Bases de Cálculo", MARGIN, y, sectionPaint)
                y += 16f

                payload.entries.forEach { item ->
                    if (y > PAGE_HEIGHT - 130f) nextPage()
                    canvas.drawText(
                        "${item.worker.fullName} — CI: ${item.worker.documentId} (Reglas v${item.entry.ruleVersionUsed})",
                        MARGIN,
                        y,
                        bodyBoldPaint
                    )
                    y += 14f
                    val lines = payload.linesByEntryId[item.entry.id].orEmpty()
                    lines.forEach { line ->
                        if (y > PAGE_HEIGHT - 60f) nextPage()
                        val lineTitle = if (line.name.length > 34) line.name.take(33) + "…" else line.name
                        val statusShort = when (line.validationStatus) {
                            "VERIFICADO" -> "Verificado"
                            "PROVISIONAL" -> "Provisional"
                            "REQUIERE_REVISION" -> "Rev. pend."
                            "NO_APLICABLE" -> "No aplica"
                            else -> line.validationStatus
                        }
                        canvas.drawText("• $lineTitle [${line.percentageOrRate}]", MARGIN + 8f, y, bodyPaint)
                        canvas.drawText(MoneyFormatter.formatBs(BigDecimal(line.amount)), MARGIN + 345f, y, bodyBoldPaint)
                        canvas.drawText(statusShort, MARGIN + 445f, y, subtitlePaint)
                        y += 13f
                    }
                    y += 8f
                }
            }

            val anyPending = payload.entries.any { it.entry.hasPendingReview }
            if (anyPending) {
                if (y > PAGE_HEIGHT - 70f) nextPage()
                canvas.drawText(
                    "AVISO NORMATIVO: Existen conceptos marcados como provisionales o pendientes de revisión; no constituye liquidación definitiva.",
                    MARGIN,
                    y + 10f,
                    subtitlePaint
                )
            }

            drawFooter(canvas, pageNumber, subtitlePaint)
            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun drawHeader(
        canvas: Canvas,
        payload: PeriodReportPayload,
        titlePaint: Paint,
        subtitlePaint: Paint
    ): Float {
        val logoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#17324D") }
        val bar1 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val bar2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#55C3B2") }
        val bar3 = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#53B8C5") }

        val logoBox = RectF(MARGIN, MARGIN, MARGIN + 36f, MARGIN + 36f)
        canvas.drawRoundRect(logoBox, 8f, 8f, logoBg)
        canvas.drawRoundRect(RectF(MARGIN + 7f, MARGIN + 17f, MARGIN + 13f, MARGIN + 29f), 2f, 2f, bar1)
        canvas.drawRoundRect(RectF(MARGIN + 15f, MARGIN + 12f, MARGIN + 21f, MARGIN + 29f), 2f, 2f, bar2)
        canvas.drawRoundRect(RectF(MARGIN + 23f, MARGIN + 7f, MARGIN + 29f, MARGIN + 29f), 2f, 2f, bar3)

        val periodLabel = if (payload.periodMonth != null) {
            "Período: ${BolivianMonths.nameOf(payload.periodMonth)} ${payload.managementYear} (${payload.periodStatusLabel})"
        } else {
            "Resumen Anual Gestión ${payload.managementYear}"
        }
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-BO")).format(Date())

        canvas.drawText("NUVORA — ${payload.companyName}", MARGIN + 46f, MARGIN + 16f, titlePaint)
        canvas.drawText("$periodLabel  |  Generado: $dateStr", MARGIN + 46f, MARGIN + 32f, subtitlePaint)
        return MARGIN + 52f
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, subtitlePaint: Paint) {
        canvas.drawText(
            "NUVORA — Números claros. Gestión segura.  |  Página $pageNumber",
            MARGIN,
            PAGE_HEIGHT - 22f,
            subtitlePaint
        )
    }

    /**
     * Pure-Kotlin PDF 1.4 fallback generator ensuring valid PDF generation in headless/JVM
     * test environments where native libandroid_runtime PdfDocument is unavailable.
     */
    internal fun writeWithPurePdf14(payload: PeriodReportPayload, outputStream: OutputStream) {
        val periodLabel = if (payload.periodMonth != null) {
            "Periodo: ${BolivianMonths.nameOf(payload.periodMonth)} ${payload.managementYear} (${payload.periodStatusLabel})"
        } else {
            "Resumen Anual Gestion ${payload.managementYear}"
        }
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-BO")).format(Date())

        val totalGanado = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalGanado)) }
        val totalRet = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalLaborDeductions)) }
        val totalLiq = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.netPayable)) }
        val totalPat = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.employerChargesTotal)) }
        val totalProv = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.provisionsTotal)) }
        val totalEmp = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalEmployerCost)) }

        val content = StringBuilder()
        // Nuvora Balance geometric logo bars in top-left (PDF origin bottom-left)
        content.append("0.090 0.196 0.302 rg 36 772 34 34 re f\n")
        content.append("1 1 1 rg 42 778 6 12 re f\n")
        content.append("0.333 0.765 0.698 rg 50 778 6 17 re f\n")
        content.append("0.325 0.722 0.773 rg 58 778 6 22 re f\n")

        fun drawText(x: Int, y: Int, size: Int, bold: Boolean, text: String) {
            val font = if (bold) "/F2" else "/F1"
            content.append("BT $font $size Tf 0.090 0.141 0.204 rg $x $y Td (${escapePdfText(text)}) Tj ET\n")
        }

        drawText(80, 792, 16, true, "NUVORA - ${payload.companyName}")
        drawText(80, 776, 10, false, "$periodLabel | Generado: $dateStr")
        drawText(36, 745, 11, true, "Resumen Consolidado (${payload.entries.size} trabajador(es))")
        drawText(36, 728, 10, false, "Total Ganado: ${MoneyFormatter.formatBs(totalGanado)}  |  Retenciones: ${MoneyFormatter.formatBs(totalRet)}")
        drawText(36, 713, 10, true, "Liquido Pagable: ${MoneyFormatter.formatBs(totalLiq)}  |  Cargas Patronales: ${MoneyFormatter.formatBs(totalPat)}")
        drawText(36, 698, 10, false, "Provisiones: ${MoneyFormatter.formatBs(totalProv)}  |  Costo Total Empresa: ${MoneyFormatter.formatBs(totalEmp)}")

        var y = 668
        drawText(36, y, 11, true, "Detalle de Trabajadores")
        y -= 16
        payload.entries.forEach { item ->
            if (y > 80) {
                drawText(
                    36, y, 9, true,
                    "${item.worker.fullName} (CI: ${item.worker.documentId}) - Ganado: ${MoneyFormatter.formatBs(BigDecimal(item.entry.totalGanado))} - Liquido: ${MoneyFormatter.formatBs(BigDecimal(item.entry.netPayable))} - Costo: ${MoneyFormatter.formatBs(BigDecimal(item.entry.totalEmployerCost))}"
                )
                y -= 13
                payload.linesByEntryId[item.entry.id].orEmpty().forEach { line ->
                    if (y > 60) {
                        drawText(46, y, 8, false, "- ${line.name} [${line.percentageOrRate}]: ${MoneyFormatter.formatBs(BigDecimal(line.amount))} (${line.validationStatus})")
                        y -= 11
                    }
                }
                y -= 6
            }
        }
        drawText(36, 28, 9, false, "NUVORA - Numeros claros. Gestion segura.")

        val streamBytes = content.toString().toByteArray(Charsets.ISO_8859_1)
        val out = ByteArrayOutputStream()
        val offsets = mutableListOf<Int>()

        fun writeStr(s: String) {
            out.write(s.toByteArray(Charsets.ISO_8859_1))
        }

        writeStr("%PDF-1.4\n")
        offsets += out.size()
        writeStr("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        offsets += out.size()
        writeStr("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n")

        offsets += out.size()
        writeStr("3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R /F2 5 0 R >> >> /Contents 6 0 R >>\nendobj\n")

        offsets += out.size()
        writeStr("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n")

        offsets += out.size()
        writeStr("5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n")

        offsets += out.size()
        writeStr("6 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n")
        out.write(streamBytes)
        writeStr("\nendstream\nendobj\n")

        val xrefOffset = out.size()
        writeStr("xref\n0 ${offsets.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { off ->
            writeStr(String.format(Locale.US, "%010d 00000 n \n", off))
        }
        writeStr("trailer\n<< /Size ${offsets.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        outputStream.write(out.toByteArray())
    }

    private fun escapePdfText(raw: String): String = raw
        .replace("\\", "\\\\")
        .replace("(", "\\(")
        .replace(")", "\\)")
        .replace("—", "-")
        .replace("–", "-")
        .replace("…", "...")
}
