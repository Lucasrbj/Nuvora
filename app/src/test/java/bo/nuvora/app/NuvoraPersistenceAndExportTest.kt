package bo.nuvora.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import bo.nuvora.app.core.common.NuvoraDate
import bo.nuvora.app.data.backups.EncryptedBackupManager
import bo.nuvora.app.data.database.NuvoraDatabase
import bo.nuvora.app.data.exports.PdfReportGenerator
import bo.nuvora.app.data.exports.PeriodReportPayload
import bo.nuvora.app.data.exports.XlsxWorkbookWriter
import bo.nuvora.app.data.repositories.NuvoraRepository
import bo.nuvora.app.domain.models.CompanyClassification
import bo.nuvora.app.domain.models.EconomicActivity
import bo.nuvora.app.domain.models.MonthlyEntryInput
import bo.nuvora.app.domain.models.PeriodStatus
import bo.nuvora.app.domain.models.WorkShiftType
import bo.nuvora.app.domain.models.WorkerStatus
import bo.nuvora.app.domain.models.WorkerType
import bo.nuvora.app.domain.rules.BolivianLaborRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NuvoraPersistenceAndExportTest {

    private lateinit var db: NuvoraDatabase
    private lateinit var repository: NuvoraRepository
    private lateinit var backupManager: EncryptedBackupManager

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, NuvoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = NuvoraRepository(db)
        backupManager = EncryptedBackupManager(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `caso 18 gestion inicial 2026 crea exactamente doce periodos mensuales`() = runBlocking {
        repository.ensureInitialized(2026)
        val periods = repository.observePeriods(2026).first()
        assertEquals(12, periods.size)
        assertEquals((1..12).toList(), periods.map { it.month })
        assertTrue(periods.all { it.status == PeriodStatus.SIN_REGISTRO.name })
    }

    @Test
    fun `caso 24 no permite duplicar documento CI ni duplica trabajador entre meses`() = runBlocking {
        repository.ensureInitialized(2026)
        val firstSave = repository.saveWorker(
            editingWorkerId = null,
            fullName = "Carlos Mendoza",
            documentId = "8899001 LP",
            hireDateRaw = "2022-01-10",
            basicSalaryRaw = "5000.00",
            workerType = WorkerType.EMPLEADO,
            companyClassification = CompanyClassification.GENERAL,
            economicActivity = EconomicActivity.COMERCIO_SERVICIOS,
            workShiftType = WorkShiftType.DIURNA_ORDINARIA
        )
        assertTrue(firstSave.isSuccess)

        val duplicateSave = repository.saveWorker(
            editingWorkerId = null,
            fullName = "Otro Nombre",
            documentId = "8899001 lp",
            hireDateRaw = "2023-01-01",
            basicSalaryRaw = "4000.00",
            workerType = WorkerType.EMPLEADO,
            companyClassification = CompanyClassification.GENERAL,
            economicActivity = EconomicActivity.COMERCIO_SERVICIOS,
            workShiftType = WorkShiftType.DIURNA_ORDINARIA
        )
        assertTrue(duplicateSave.isFailure)

        val workerId = firstSave.getOrThrow()
        repository.saveCalculatedPayrollEntry(
            2026, 1, workerId,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 1)
        ).getOrThrow()
        repository.saveCalculatedPayrollEntry(
            2026, 2, workerId,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 2)
        ).getOrThrow()

        assertEquals(1, repository.observeWorkers().first().size)
        assertEquals(2, repository.observeEntriesByYear(2026).first().size)
    }

    @Test
    fun `caso 19 y 20 modificacion de parametros conservando planillas historicas y retiro logico`() = runBlocking {
        repository.ensureInitialized(2026)
        val workerId = repository.saveWorker(
            null, "Lucía Rojas", "7711223 CB", "2022-02-01", "5000.00",
            WorkerType.EMPLEADO, CompanyClassification.GENERAL,
            EconomicActivity.COMERCIO_SERVICIOS, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()

        // Calcular Enero 2026 con SMN v1 (3300)
        val janEntryId = repository.saveCalculatedPayrollEntry(
            2026, 1, workerId,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 1)
        ).getOrThrow()
        repository.closePeriod(2026, 1).getOrThrow()

        // Actualizar SMN a Bs 3500 -> Reglas v2
        val newVersion = repository.updateRuleParameter(
            parameterCode = BolivianLaborRules.PARAM_SMN,
            newValueRaw = "3500.00",
            normativeSource = "Resolución Ministerial Prueba",
            normativeArticle = "Art. 1",
            effectiveDate = "2026-05-01"
        ).getOrThrow()
        assertEquals(2, newVersion)

        // Retiro lógico del trabajador
        repository.retireWorkerLogically(workerId, NuvoraDate(2026, 4, 30)).getOrThrow()
        val retiredWorker = repository.getWorkerById(workerId)!!
        assertEquals(WorkerStatus.RETIRADO.name, retiredWorker.status)

        // La planilla histórica de Enero 2026 debe conservarse intacta con v1 (bono 5% de 3300 = 165.00)
        val janEntry = repository.getEntryById(janEntryId)!!
        assertEquals(1, janEntry.ruleVersionUsed)
        assertEquals("165.00", janEntry.seniorityBonus)

        val versions = repository.observeRuleVersions().first()
        assertTrue(versions.any { it.version == 2 && it.previousValue == "Bs 3.300,00" && it.newValue == "Bs 3.500,00" })
    }

    @Test
    fun `casos 25 y 26 exportacion real PDF y XLSX con hojas y formatos`() = runBlocking {
        repository.ensureInitialized(2026)
        val workerId = repository.saveWorker(
            null, "Roberto Flores", "5544332 SC", "2020-01-01", "6000.00",
            WorkerType.EMPLEADO, CompanyClassification.GENERAL,
            EconomicActivity.INDUSTRIA_MANUFACTURA, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()
        val entryId = repository.saveCalculatedPayrollEntry(
            2026, 3, workerId,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 3, overtimeDayHours = BigDecimal("4"))
        ).getOrThrow()

        val entries = repository.getEntriesWithWorkersForPeriod(2026, 3)
        val lines = repository.getLinesByEntryOnce(entryId)
        val payload = PeriodReportPayload(
            companyName = "Nuvora Test S.R.L.",
            managementYear = 2026,
            periodMonth = 3,
            periodStatusLabel = "Calculado",
            entries = entries,
            linesByEntryId = mapOf(entryId to lines)
        )

        // PDF verification
        val pdfOut = ByteArrayOutputStream()
        PdfReportGenerator.writePeriodPdf(payload, pdfOut)
        val pdfBytes = pdfOut.toByteArray()
        assertTrue(pdfBytes.size > 500)
        val pdfText = String(pdfBytes, Charsets.ISO_8859_1)
        assertTrue(pdfText.startsWith("%PDF-"))
        assertTrue(pdfText.contains("%%EOF"))
        assertTrue(pdfText.contains("Roberto Flores"))
        assertTrue(pdfText.contains("5544332 SC"))

        // XLSX verification (must be valid OOXML ZIP, not CSV)
        val xlsxOut = ByteArrayOutputStream()
        XlsxWorkbookWriter.writePeriodWorkbook(payload, xlsxOut)
        val xlsxBytes = xlsxOut.toByteArray()
        assertTrue(xlsxBytes.size > 500)

        val zipEntries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zip ->
            var ze = zip.nextEntry
            while (ze != null) {
                zipEntries[ze.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                ze = zip.nextEntry
            }
        }
        assertTrue(zipEntries.containsKey("[Content_Types].xml"))
        assertTrue(zipEntries.containsKey("xl/workbook.xml"))
        assertTrue(zipEntries.containsKey("xl/styles.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet2.xml"))
        assertTrue(zipEntries.containsKey("xl/worksheets/sheet3.xml"))
        assertTrue(zipEntries["xl/worksheets/sheet2.xml"]!!.contains("Roberto Flores"))
        assertTrue(zipEntries["xl/worksheets/sheet2.xml"]!!.contains("5544332 SC"))
    }

    @Test
    fun `caso 27 respaldo cifrado y restauracion completa tras borrado`() = runBlocking {
        repository.ensureInitialized(2026)
        val workerId = repository.saveWorker(
            null, "Elena Vargas", "3322110 LP", "2023-05-01", "7500.00",
            WorkerType.OBRERO, CompanyClassification.PRODUCTIVA,
            EconomicActivity.INDUSTRIA_MANUFACTURA, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()
        repository.saveCalculatedPayrollEntry(
            2026, 6, workerId,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 6)
        ).getOrThrow()

        val encryptedBytes = backupManager.exportEncryptedBackup("ClaveSegura2026").getOrThrow()

        // Wrong password must fail
        val wrongRestore = backupManager.restoreEncryptedBackup(encryptedBytes, "ClaveIncorrecta")
        assertTrue(wrongRestore.isFailure)

        // Wipe database completely
        db.calculationSnapshotDao().deleteAll()
        db.payrollLineDao().deleteAll()
        db.payrollEntryDao().deleteAll()
        db.payrollPeriodDao().deleteAll()
        db.workerDao().deleteAll()
        assertEquals(0, repository.observeWorkers().first().size)

        // Restore with correct password
        val restoreResult = backupManager.restoreEncryptedBackup(encryptedBytes, "ClaveSegura2026")
        assertTrue(restoreResult.isSuccess)

        val restoredWorkers = repository.observeWorkers().first()
        assertEquals(1, restoredWorkers.size)
        assertEquals("Elena Vargas", restoredWorkers.first().fullName)
        val restoredEntries = repository.observeEntriesByYear(2026).first()
        assertEquals(1, restoredEntries.size)
        assertNotNull(repository.getPeriod(2026, 6))
    }

    @Test
    fun `auditoria calculo general procesa activos pendientes sin sobrescribir y excluye retirados`() = runBlocking {
        repository.ensureInitialized(2026)
        val w1 = repository.saveWorker(
            null, "Ana Morales", "1010101 LP", "2023-01-10", "5000.00",
            WorkerType.EMPLEADO, CompanyClassification.GENERAL,
            EconomicActivity.COMERCIO_SERVICIOS, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()
        val w2 = repository.saveWorker(
            null, "Luis Paredes", "2020202 CB", "2021-01-10", "4000.00",
            WorkerType.EMPLEADO, CompanyClassification.GENERAL,
            EconomicActivity.COMERCIO_SERVICIOS, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()
        val w3 = repository.saveWorker(
            null, "Pedro Salinas", "3030303 SC", "2020-01-10", "4500.00",
            WorkerType.OBRERO, CompanyClassification.GENERAL,
            EconomicActivity.COMERCIO_SERVICIOS, WorkShiftType.DIURNA_ORDINARIA
        ).getOrThrow()
        repository.retireWorkerLogically(w3, NuvoraDate(2026, 2, 15)).getOrThrow()

        // w1 already calculated with 4 overtime hours in April
        repository.saveCalculatedPayrollEntry(
            2026, 4, w1,
            MonthlyEntryInput(periodYear = 2026, periodMonth = 4, overtimeDayHours = BigDecimal("4"))
        ).getOrThrow()

        // Batch calculate remaining active workers (should only process w2)
        val processedCount = repository.calculateAllActiveWorkersForPeriod(2026, 4).getOrThrow()
        assertEquals(1, processedCount)

        val entries = repository.getEntriesWithWorkersForPeriod(2026, 4)
        assertEquals(2, entries.size)
        val w1Entry = entries.first { it.worker.id == w1 }.entry
        val w2Entry = entries.first { it.worker.id == w2 }.entry
        assertEquals("4", w1Entry.overtimeDayHours)
        assertEquals(30, w2Entry.workedDays)
        assertEquals(PeriodStatus.CALCULADO.name, repository.getPeriod(2026, 4)?.status)
    }

    @Test
    fun `auditoria edicion de parametros ampliados SIP patronal y horas extras versiona reglas`() = runBlocking {
        repository.ensureInitialized(2026)

        val v2 = repository.updateRuleParameter(
            parameterCode = BolivianLaborRules.PARAM_SIP_RIESGO_COMUN,
            newValueRaw = "1.80",
            normativeSource = "Resolución Prueba",
            normativeArticle = "Art. 83",
            effectiveDate = "2026-06-01"
        ).getOrThrow()
        assertEquals(2, v2)

        val v3 = repository.updateRuleParameter(
            parameterCode = BolivianLaborRules.PARAM_PATRONAL_PROVIVIENDA,
            newValueRaw = "2.50",
            normativeSource = "Decreto Prueba",
            normativeArticle = "Art. 2",
            effectiveDate = "2026-06-01"
        ).getOrThrow()
        assertEquals(3, v3)

        val v4 = repository.updateRuleParameter(
            parameterCode = BolivianLaborRules.PARAM_HORAS_EXTRAS_DIURNAS,
            newValueRaw = "2.25",
            normativeSource = "Reglamento Prueba",
            normativeArticle = "Art. 55",
            effectiveDate = "2026-06-01"
        ).getOrThrow()
        assertEquals(4, v4)

        val activeRules = repository.getActiveRuleConfig()
        assertEquals(BigDecimal("1.80"), activeRules.sipRiesgoComunPct)
        assertEquals(BigDecimal("2.50"), activeRules.employerProviviendaPct)
        assertEquals(BigDecimal("2.25"), activeRules.overtimeDayMultiplier)
    }
}
