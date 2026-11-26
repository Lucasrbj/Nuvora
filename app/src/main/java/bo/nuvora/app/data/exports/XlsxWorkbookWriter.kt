package bo.nuvora.app.data.exports

import bo.nuvora.app.core.common.BolivianMonths
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.repositories.PeriodEntryWithWorker
import bo.nuvora.app.domain.models.LegalValidationStatus
import bo.nuvora.app.domain.models.LineCategory
import java.io.OutputStream
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Generates genuine Office Open XML (.xlsx) spreadsheets compatible with Microsoft Excel,
 * LibreOffice Calc, and Google Sheets, including currency styles and multiple worksheets.
 */
object XlsxWorkbookWriter {

    fun writePeriodWorkbook(payload: PeriodReportPayload, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", contentTypesXml())
            writeZipEntry(zip, "_rels/.rels", rootRelsXml())
            writeZipEntry(zip, "xl/workbook.xml", workbookXml())
            writeZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipEntry(zip, "xl/styles.xml", stylesXml())
            writeZipEntry(zip, "xl/worksheets/sheet1.xml", buildSummarySheet(payload))
            writeZipEntry(zip, "xl/worksheets/sheet2.xml", buildPayrollDetailSheet(payload))
            writeZipEntry(zip, "xl/worksheets/sheet3.xml", buildConceptLinesSheet(payload.entries, payload.linesByEntryId))
        }
    }

    private fun writeZipEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildSummarySheet(payload: PeriodReportPayload): String {
        val periodLabel = payload.periodMonth?.let { "${BolivianMonths.nameOf(it)} ${payload.managementYear}" }
            ?: "Resumen Anual ${payload.managementYear}"
        val generatedAt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-BO")).format(Date())

        val totalGanado = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalGanado)) }
        val totalSip = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.sipTotal)) }
        val totalAns = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.ansTotal)) }
        val totalRcIva = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.rcIvaNetPayable)) }
        val totalDeductions = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalLaborDeductions)) }
        val totalLiquido = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.netPayable)) }
        val totalPatronal = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.employerChargesTotal)) }
        val totalAguinaldo = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.aguinaldoProvision)) }
        val totalIndemnizacion = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.indemnizacionProvision)) }
        val totalProvisiones = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.provisionsTotal)) }
        val totalDirecto = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.directEmployerCost)) }
        val totalEmpresa = payload.entries.fold(BigDecimal.ZERO) { a, e -> a.add(BigDecimal(e.entry.totalEmployerCost)) }

        val rows = StringBuilder()
        rows.append(rowXml(1, listOf(strCell("A1", "NUVORA — PLANILLA DE SUELDOS Y SALARIOS", 1))))
        rows.append(rowXml(2, listOf(strCell("A2", "Empresa:", 3), strCell("B2", payload.companyName, 0))))
        rows.append(rowXml(3, listOf(strCell("A3", "Gestión / Período:", 3), strCell("B3", periodLabel, 0))))
        rows.append(rowXml(4, listOf(strCell("A4", "Estado:", 3), strCell("B4", payload.periodStatusLabel, 0))))
        rows.append(rowXml(5, listOf(strCell("A5", "Fecha de generación:", 3), strCell("B5", generatedAt, 0))))
        rows.append(rowXml(6, listOf(strCell("A6", "Trabajadores procesados:", 3), numCell("B6", payload.entries.size.toString(), 0))))

        rows.append(rowXml(8, listOf(strCell("A8", "Concepto Consolidado", 1), strCell("B8", "Importe (Bs)", 1))))
        val summaryPairs = listOf(
            "Total Ganado" to totalGanado,
            "Retención SIP (12,71%)" to totalSip,
            "Aporte Nacional Solidario" to totalAns,
            "RC-IVA Neto Retenido" to totalRcIva,
            "Total Retenciones y Descuentos" to totalDeductions,
            "Líquido Pagable" to totalLiquido,
            "Cargas Patronales" to totalPatronal,
            "Provisión Aguinaldo (1/12)" to totalAguinaldo,
            "Provisión Indemnización (1/12)" to totalIndemnizacion,
            "Total Provisiones" to totalProvisiones,
            "Costo Directo Empresa" to totalDirecto,
            "Costo Total Empresa" to totalEmpresa
        )
        summaryPairs.forEachIndexed { idx, (label, amount) ->
            val r = 9 + idx
            val style = if (label == "Líquido Pagable" || label == "Costo Total Empresa") 4 else 2
            rows.append(rowXml(r, listOf(strCell("A$r", label, if (style == 4) 3 else 0), numCell("B$r", amount.toPlainString(), style))))
        }

        return wrapWorksheet(
            colsXml = """<cols><col min="1" max="1" width="38" customWidth="1"/><col min="2" max="2" width="24" customWidth="1"/></cols>""",
            rowsXml = rows.toString()
        )
    }

    private fun buildPayrollDetailSheet(payload: PeriodReportPayload): String {
        val headers = listOf(
            "N°", "CI", "Nombre Completo", "Tipo", "Días", "Haber Ganado",
            "Bono Antigüedad", "Horas Extras", "Otros Ing.", "Total Ganado",
            "SIP 12,71%", "ANS", "RC-IVA", "Otros Desc.", "Total Retenc.",
            "Líquido Pagable", "Cargas Patronales", "Aguinaldo Prov.",
            "Indemniz. Prov.", "Costo Directo", "Costo Total Empresa", "Estado"
        )
        val rows = StringBuilder()
        rows.append(rowXml(1, headers.mapIndexed { i, h -> strCell("${colName(i)}1", h, 1) }))

        payload.entries.forEachIndexed { idx, item ->
            val r = idx + 2
            val e = item.entry
            val w = item.worker
            val cells = listOf(
                numCell("A$r", (idx + 1).toString(), 0),
                strCell("B$r", w.documentId, 0),
                strCell("C$r", w.fullName, 0),
                strCell("D$r", w.workerType, 0),
                numCell("E$r", e.workedDays.toString(), 0),
                numCell("F$r", e.earnedBasicSalary, 2),
                numCell("G$r", e.seniorityBonus, 2),
                numCell("H$r", e.overtimeDayAmount, 2),
                numCell("I$r", e.otherTaxableIncome, 2),
                numCell("J$r", e.totalGanado, 2),
                numCell("K$r", e.sipTotal, 2),
                numCell("L$r", e.ansTotal, 2),
                numCell("M$r", e.rcIvaNetPayable, 2),
                numCell("N$r", e.otherDeductionsTotal, 2),
                numCell("O$r", e.totalLaborDeductions, 2),
                numCell("P$r", e.netPayable, 4),
                numCell("Q$r", e.employerChargesTotal, 2),
                numCell("R$r", e.aguinaldoProvision, 2),
                numCell("S$r", e.indemnizacionProvision, 2),
                numCell("T$r", e.directEmployerCost, 2),
                numCell("U$r", e.totalEmployerCost, 4),
                strCell("V$r", if (e.hasPendingReview) "Pendiente revisión" else "Verificado", 0)
            )
            rows.append(rowXml(r, cells))
        }

        if (payload.entries.isNotEmpty()) {
            val totalRow = payload.entries.size + 2
            val lastDataRow = payload.entries.size + 1
            val cells = mutableListOf<String>()
            cells += strCell("A$totalRow", "TOTAL", 3)
            cells += strCell("C$totalRow", "${payload.entries.size} trabajador(es)", 3)
            for (colIdx in 5..20) {
                val c = colName(colIdx)
                cells += formulaCell("$c$totalRow", "SUM(${c}2:${c}$lastDataRow)", 4)
            }
            rows.append(rowXml(totalRow, cells))
        }

        val cols = """<cols><col min="1" max="1" width="6" customWidth="1"/><col min="2" max="2" width="14" customWidth="1"/><col min="3" max="3" width="28" customWidth="1"/><col min="6" max="21" width="18" customWidth="1"/></cols>"""
        return wrapWorksheet(cols, rows.toString())
    }

    private fun buildConceptLinesSheet(
        entries: List<PeriodEntryWithWorker>,
        linesByEntryId: Map<Long, List<PayrollLineEntity>>
    ): String {
        val headers = listOf(
            "Trabajador", "CI", "Categoría", "Concepto", "Base Imponible",
            "Porcentaje / Tasa", "Fórmula", "Importe (Bs)", "Fuente Normativa", "Estado"
        )
        val rows = StringBuilder()
        rows.append(rowXml(1, headers.mapIndexed { i, h -> strCell("${colName(i)}1", h, 1) }))

        var rowNum = 2
        entries.forEach { item ->
            val lines = linesByEntryId[item.entry.id].orEmpty()
            lines.forEach { line ->
                val catLabel = LineCategory.entries.firstOrNull { it.name == line.category }?.label ?: line.category
                val statusLabel = LegalValidationStatus.entries.firstOrNull { it.name == line.validationStatus }?.label ?: line.validationStatus
                val cells = listOf(
                    strCell("A$rowNum", item.worker.fullName, 0),
                    strCell("B$rowNum", item.worker.documentId, 0),
                    strCell("C$rowNum", catLabel, 0),
                    strCell("D$rowNum", line.name, 0),
                    numCell("E$rowNum", line.taxableBase, 2),
                    strCell("F$rowNum", line.percentageOrRate, 0),
                    strCell("G$rowNum", line.formulaDescription, 0),
                    numCell("H$rowNum", line.amount, 2),
                    strCell("I$rowNum", "${line.normativeSource} (${line.normativeReference})", 0),
                    strCell("J$rowNum", statusLabel, 0)
                )
                rows.append(rowXml(rowNum, cells))
                rowNum += 1
            }
        }
        val cols = """<cols><col min="1" max="1" width="26" customWidth="1"/><col min="4" max="4" width="32" customWidth="1"/><col min="7" max="7" width="38" customWidth="1"/><col min="9" max="9" width="34" customWidth="1"/></cols>"""
        return wrapWorksheet(cols, rows.toString())
    }

    private fun colName(index: Int): String {
        var idx = index
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = idx / 26 - 1
        }
        return sb.toString()
    }

    private fun rowXml(rowNum: Int, cells: List<String>): String =
        """<row r="$rowNum">${cells.joinToString("")}</row>"""

    private fun strCell(ref: String, value: String, styleId: Int): String =
        """<c r="$ref" t="inlineStr" s="$styleId"><is><t>${escapeXml(value)}</t></is></c>"""

    private fun numCell(ref: String, numericValue: String, styleId: Int): String =
        """<c r="$ref" s="$styleId"><v>$numericValue</v></c>"""

    private fun formulaCell(ref: String, formula: String, styleId: Int): String =
        """<c r="$ref" s="$styleId"><f>$formula</f></c>"""

    private fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun wrapWorksheet(colsXml: String, rowsXml: String): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  $colsXml
  <sheetData>$rowsXml</sheetData>
</worksheet>"""

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Resumen" sheetId="1" r:id="rId1"/>
    <sheet name="Planilla General" sheetId="2" r:id="rId2"/>
    <sheet name="Detalle Conceptos" sheetId="3" r:id="rId3"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="&quot;Bs &quot;#,##0.00"/>
  </numFmts>
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF17324D"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF17324D"/></patternFill></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="5">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="164" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
}
