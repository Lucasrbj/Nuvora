package bo.nuvora.app.data.backups

import androidx.room.withTransaction
import bo.nuvora.app.core.security.BackupCrypto
import bo.nuvora.app.data.database.NuvoraDatabase
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.CalculationSnapshotEntity
import bo.nuvora.app.data.entities.ManagementConfigEntity
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.PayrollPeriodEntity
import bo.nuvora.app.data.entities.RuleSetEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.data.entities.WorkerEntity
import org.json.JSONArray
import org.json.JSONObject

class EncryptedBackupManager(private val db: NuvoraDatabase) {

    suspend fun exportEncryptedBackup(password: String): Result<ByteArray> = runCatching {
        require(password.length >= 6) { "La contraseña debe tener al menos 6 caracteres." }
        val jsonPayload = serializeDatabaseToJson()
        val encrypted = BackupCrypto.encrypt(jsonPayload, password)
        db.auditEventDao().insert(
            AuditEventEntity(
                timestamp = System.currentTimeMillis(),
                eventType = "BACKUP_EXPORTED",
                entityType = "Database",
                entityId = null,
                summary = "Respaldo cifrado exportado",
                details = "Copia de seguridad protegida con PBKDF2-SHA256 + AES-256-GCM.",
                actor = "Usuario"
            )
        )
        encrypted
    }

    suspend fun restoreEncryptedBackup(encryptedBytes: ByteArray, password: String): Result<Int> = runCatching {
        val jsonRaw = try {
            BackupCrypto.decrypt(encryptedBytes, password)
        } catch (ex: Exception) {
            throw IllegalArgumentException("No se pudo descifrar el respaldo. Verifique la contraseña o el archivo.", ex)
        }

        val root = JSONObject(jsonRaw)
        require(root.optInt("schemaVersion", 0) == 1) { "Versión de respaldo no compatible." }

        val managements = parseManagements(root.getJSONArray("managements"))
        val workers = parseWorkers(root.getJSONArray("workers"))
        val periods = parsePeriods(root.getJSONArray("periods"))
        val entries = parseEntries(root.getJSONArray("entries"))
        val lines = parseLines(root.getJSONArray("lines"))
        val ruleSets = parseRuleSets(root.getJSONArray("ruleSets"))
        val ruleVersions = parseRuleVersions(root.getJSONArray("ruleVersions"))
        val snapshots = parseSnapshots(root.getJSONArray("snapshots"))
        val audits = parseAuditEvents(root.getJSONArray("auditEvents"))

        db.withTransaction {
            db.calculationSnapshotDao().deleteAll()
            db.payrollLineDao().deleteAll()
            db.payrollEntryDao().deleteAll()
            db.payrollPeriodDao().deleteAll()
            db.workerDao().deleteAll()
            db.ruleVersionDao().deleteAll()
            db.ruleSetDao().deleteAll()
            db.managementConfigDao().deleteAll()
            db.auditEventDao().deleteAll()

            managements.forEach { db.managementConfigDao().upsert(it) }
            db.workerDao().insertAll(workers)
            db.payrollPeriodDao().insertAll(periods)
            db.payrollEntryDao().insertAll(entries)
            db.payrollLineDao().insertAll(lines)
            db.ruleSetDao().insertAll(ruleSets)
            db.ruleVersionDao().insertAll(ruleVersions)
            db.calculationSnapshotDao().insertAll(snapshots)
            db.auditEventDao().insertAll(audits)

            db.auditEventDao().insert(
                AuditEventEntity(
                    timestamp = System.currentTimeMillis(),
                    eventType = "BACKUP_RESTORED",
                    entityType = "Database",
                    entityId = null,
                    summary = "Respaldo cifrado restaurado",
                    details = "Se restauraron ${workers.size} trabajadores y ${entries.size} registros de planilla.",
                    actor = "Usuario"
                )
            )
        }
        workers.size + entries.size
    }

    private suspend fun serializeDatabaseToJson(): String {
        val root = JSONObject()
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("managements", JSONArray().apply {
            db.managementConfigDao().getAllOnce().forEach { m ->
                put(JSONObject().apply {
                    put("year", m.year)
                    put("companyName", m.companyName)
                    put("companyClassification", m.companyClassification)
                    put("economicActivity", m.economicActivity)
                    put("isActive", m.isActive)
                    put("isClosed", m.isClosed)
                    put("createdAt", m.createdAt)
                    put("updatedAt", m.updatedAt)
                })
            }
        })

        root.put("workers", JSONArray().apply {
            db.workerDao().getAllOnce().forEach { w ->
                put(JSONObject().apply {
                    put("id", w.id)
                    put("fullName", w.fullName)
                    put("documentId", w.documentId)
                    put("hireDateIso", w.hireDateIso)
                    put("basicSalary", w.basicSalary)
                    put("workerType", w.workerType)
                    put("companyClassification", w.companyClassification)
                    put("economicActivity", w.economicActivity)
                    put("workShiftType", w.workShiftType)
                    put("status", w.status)
                    put("retirementDateIso", w.retirementDateIso)
                    put("createdAt", w.createdAt)
                    put("updatedAt", w.updatedAt)
                })
            }
        })

        root.put("periods", JSONArray().apply {
            db.payrollPeriodDao().getAllOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("managementYear", p.managementYear)
                    put("month", p.month)
                    put("status", p.status)
                    put("closedAt", p.closedAt)
                    put("reopenReason", p.reopenReason)
                    put("updatedAt", p.updatedAt)
                })
            }
        })

        root.put("entries", JSONArray().apply {
            db.payrollEntryDao().getAllOnce().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("periodId", e.periodId)
                    put("workerId", e.workerId)
                    put("workedDays", e.workedDays)
                    put("unpaidAbsenceDays", e.unpaidAbsenceDays)
                    put("overtimeDayHours", e.overtimeDayHours)
                    put("nightHours", e.nightHours)
                    put("holidayHours", e.holidayHours)
                    put("sundayHours", e.sundayHours)
                    put("otherTaxableIncome", e.otherTaxableIncome)
                    put("allowancesViaticos", e.allowancesViaticos)
                    put("advances", e.advances)
                    put("authorizedDeductions", e.authorizedDeductions)
                    put("rcIvaForm110TaxCredit", e.rcIvaForm110TaxCredit)
                    put("rcIvaPriorBalance", e.rcIvaPriorBalance)
                    put("usedVacationDays", e.usedVacationDays)
                    put("lastThreeMonthsAvgSalary", e.lastThreeMonthsAvgSalary)
                    put("earnedBasicSalary", e.earnedBasicSalary)
                    put("seniorityYears", e.seniorityYears)
                    put("seniorityPercentage", e.seniorityPercentage)
                    put("seniorityBonus", e.seniorityBonus)
                    put("overtimeDayAmount", e.overtimeDayAmount)
                    put("totalGanado", e.totalGanado)
                    put("sipTotal", e.sipTotal)
                    put("ansTotal", e.ansTotal)
                    put("rcIvaNetPayable", e.rcIvaNetPayable)
                    put("rcIvaNewCarryForwardBalance", e.rcIvaNewCarryForwardBalance)
                    put("otherDeductionsTotal", e.otherDeductionsTotal)
                    put("totalLaborDeductions", e.totalLaborDeductions)
                    put("netPayable", e.netPayable)
                    put("employerChargesTotal", e.employerChargesTotal)
                    put("aguinaldoProvision", e.aguinaldoProvision)
                    put("indemnizacionProvision", e.indemnizacionProvision)
                    put("provisionsTotal", e.provisionsTotal)
                    put("directEmployerCost", e.directEmployerCost)
                    put("totalEmployerCost", e.totalEmployerCost)
                    put("vacationAnnualDays", e.vacationAnnualDays)
                    put("vacationPendingDays", e.vacationPendingDays)
                    put("hasPendingReview", e.hasPendingReview)
                    put("pendingReviewReasonsJson", e.pendingReviewReasonsJson)
                    put("validationWarningsJson", e.validationWarningsJson)
                    put("ruleVersionUsed", e.ruleVersionUsed)
                    put("createdAt", e.createdAt)
                    put("updatedAt", e.updatedAt)
                })
            }
        })

        root.put("lines", JSONArray().apply {
            db.payrollLineDao().getAllOnce().forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id)
                    put("entryId", l.entryId)
                    put("code", l.code)
                    put("category", l.category)
                    put("name", l.name)
                    put("taxableBase", l.taxableBase)
                    put("percentageOrRate", l.percentageOrRate)
                    put("formulaDescription", l.formulaDescription)
                    put("amount", l.amount)
                    put("normativeSource", l.normativeSource)
                    put("normativeReference", l.normativeReference)
                    put("validationStatus", l.validationStatus)
                    put("calculationProcedure", l.calculationProcedure)
                    put("sortOrder", l.sortOrder)
                })
            }
        })

        root.put("ruleSets", JSONArray().apply {
            db.ruleSetDao().getAllOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("code", r.code)
                    put("name", r.name)
                    put("description", r.description)
                    put("currentVersion", r.currentVersion)
                    put("smnAmount", r.smnAmount)
                    put("sipCotizacionPct", r.sipCotizacionPct)
                    put("sipRiesgoComunPct", r.sipRiesgoComunPct)
                    put("sipSolidarioAseguradoPct", r.sipSolidarioAseguradoPct)
                    put("sipComisionPct", r.sipComisionPct)
                    put("ansBracket1Threshold", r.ansBracket1Threshold)
                    put("ansBracket1Pct", r.ansBracket1Pct)
                    put("ansBracket2Threshold", r.ansBracket2Threshold)
                    put("ansBracket2Pct", r.ansBracket2Pct)
                    put("ansBracket3Threshold", r.ansBracket3Threshold)
                    put("ansBracket3Pct", r.ansBracket3Pct)
                    put("rcIvaRatePct", r.rcIvaRatePct)
                    put("rcIvaMinNonTaxableSmnCount", r.rcIvaMinNonTaxableSmnCount)
                    put("rcIvaTaxCreditSmnCount", r.rcIvaTaxCreditSmnCount)
                    put("employerCnsPct", r.employerCnsPct)
                    put("employerRiesgoProfesionalPct", r.employerRiesgoProfesionalPct)
                    put("employerProviviendaPct", r.employerProviviendaPct)
                    put("employerSolidarioPatronalPct", r.employerSolidarioPatronalPct)
                    put("employerMiningExtraPct", r.employerMiningExtraPct)
                    put("enableMiningExtraForMiningActivity", r.enableMiningExtraForMiningActivity)
                    put("overtimeDayMultiplier", r.overtimeDayMultiplier)
                    put("overtimeMonthlyReferenceLimitHours", r.overtimeMonthlyReferenceLimitHours)
                    put("isActive", r.isActive)
                    put("createdAt", r.createdAt)
                    put("updatedAt", r.updatedAt)
                })
            }
        })

        root.put("ruleVersions", JSONArray().apply {
            db.ruleVersionDao().getAllOnce().forEach { v ->
                put(JSONObject().apply {
                    put("id", v.id)
                    put("ruleSetId", v.ruleSetId)
                    put("version", v.version)
                    put("parameterCode", v.parameterCode)
                    put("parameterName", v.parameterName)
                    put("previousValue", v.previousValue)
                    put("newValue", v.newValue)
                    put("normativeSource", v.normativeSource)
                    put("normativeArticle", v.normativeArticle)
                    put("publicationDate", v.publicationDate)
                    put("effectiveDate", v.effectiveDate)
                    put("taxBaseDescription", v.taxBaseDescription)
                    put("applicationConditions", v.applicationConditions)
                    put("validationStatus", v.validationStatus)
                    put("changedBy", v.changedBy)
                    put("changedAt", v.changedAt)
                })
            }
        })

        root.put("snapshots", JSONArray().apply {
            db.calculationSnapshotDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("entryId", s.entryId)
                    put("periodId", s.periodId)
                    put("workerId", s.workerId)
                    put("ruleVersion", s.ruleVersion)
                    put("snapshotJson", s.snapshotJson)
                    put("createdAt", s.createdAt)
                })
            }
        })

        root.put("auditEvents", JSONArray().apply {
            db.auditEventDao().getAllOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("timestamp", a.timestamp)
                    put("eventType", a.eventType)
                    put("entityType", a.entityType)
                    put("entityId", a.entityId)
                    put("summary", a.summary)
                    put("details", a.details)
                    put("actor", a.actor)
                })
            }
        })
        return root.toString()
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key)) null else optString(key)

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key)) null else optLong(key)

    private fun parseManagements(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        ManagementConfigEntity(
            year = o.getInt("year"),
            companyName = o.getString("companyName"),
            companyClassification = o.getString("companyClassification"),
            economicActivity = o.getString("economicActivity"),
            isActive = o.getBoolean("isActive"),
            isClosed = o.getBoolean("isClosed"),
            createdAt = o.getLong("createdAt"),
            updatedAt = o.getLong("updatedAt")
        )
    }

    private fun parseWorkers(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        WorkerEntity(
            id = o.getLong("id"),
            fullName = o.getString("fullName"),
            documentId = o.getString("documentId"),
            hireDateIso = o.getString("hireDateIso"),
            basicSalary = o.getString("basicSalary"),
            workerType = o.getString("workerType"),
            companyClassification = o.getString("companyClassification"),
            economicActivity = o.getString("economicActivity"),
            workShiftType = o.getString("workShiftType"),
            status = o.getString("status"),
            retirementDateIso = o.optStringOrNull("retirementDateIso"),
            createdAt = o.getLong("createdAt"),
            updatedAt = o.getLong("updatedAt")
        )
    }

    private fun parsePeriods(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        PayrollPeriodEntity(
            id = o.getLong("id"),
            managementYear = o.getInt("managementYear"),
            month = o.getInt("month"),
            status = o.getString("status"),
            closedAt = o.optLongOrNull("closedAt"),
            reopenReason = o.optStringOrNull("reopenReason"),
            updatedAt = o.getLong("updatedAt")
        )
    }

    private fun parseEntries(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        PayrollEntryEntity(
            id = o.getLong("id"),
            periodId = o.getLong("periodId"),
            workerId = o.getLong("workerId"),
            workedDays = o.getInt("workedDays"),
            unpaidAbsenceDays = o.getInt("unpaidAbsenceDays"),
            overtimeDayHours = o.getString("overtimeDayHours"),
            nightHours = o.getString("nightHours"),
            holidayHours = o.getString("holidayHours"),
            sundayHours = o.getString("sundayHours"),
            otherTaxableIncome = o.getString("otherTaxableIncome"),
            allowancesViaticos = o.getString("allowancesViaticos"),
            advances = o.getString("advances"),
            authorizedDeductions = o.getString("authorizedDeductions"),
            rcIvaForm110TaxCredit = o.getString("rcIvaForm110TaxCredit"),
            rcIvaPriorBalance = o.getString("rcIvaPriorBalance"),
            usedVacationDays = o.getString("usedVacationDays"),
            lastThreeMonthsAvgSalary = o.optStringOrNull("lastThreeMonthsAvgSalary"),
            earnedBasicSalary = o.getString("earnedBasicSalary"),
            seniorityYears = o.getInt("seniorityYears"),
            seniorityPercentage = o.getString("seniorityPercentage"),
            seniorityBonus = o.getString("seniorityBonus"),
            overtimeDayAmount = o.getString("overtimeDayAmount"),
            totalGanado = o.getString("totalGanado"),
            sipTotal = o.getString("sipTotal"),
            ansTotal = o.getString("ansTotal"),
            rcIvaNetPayable = o.getString("rcIvaNetPayable"),
            rcIvaNewCarryForwardBalance = o.getString("rcIvaNewCarryForwardBalance"),
            otherDeductionsTotal = o.getString("otherDeductionsTotal"),
            totalLaborDeductions = o.getString("totalLaborDeductions"),
            netPayable = o.getString("netPayable"),
            employerChargesTotal = o.getString("employerChargesTotal"),
            aguinaldoProvision = o.getString("aguinaldoProvision"),
            indemnizacionProvision = o.getString("indemnizacionProvision"),
            provisionsTotal = o.getString("provisionsTotal"),
            directEmployerCost = o.getString("directEmployerCost"),
            totalEmployerCost = o.getString("totalEmployerCost"),
            vacationAnnualDays = o.getInt("vacationAnnualDays"),
            vacationPendingDays = o.getString("vacationPendingDays"),
            hasPendingReview = o.getBoolean("hasPendingReview"),
            pendingReviewReasonsJson = o.getString("pendingReviewReasonsJson"),
            validationWarningsJson = o.getString("validationWarningsJson"),
            ruleVersionUsed = o.getInt("ruleVersionUsed"),
            createdAt = o.getLong("createdAt"),
            updatedAt = o.getLong("updatedAt")
        )
    }

    private fun parseLines(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        PayrollLineEntity(
            id = o.getLong("id"),
            entryId = o.getLong("entryId"),
            code = o.getString("code"),
            category = o.getString("category"),
            name = o.getString("name"),
            taxableBase = o.getString("taxableBase"),
            percentageOrRate = o.getString("percentageOrRate"),
            formulaDescription = o.getString("formulaDescription"),
            amount = o.getString("amount"),
            normativeSource = o.getString("normativeSource"),
            normativeReference = o.getString("normativeReference"),
            validationStatus = o.getString("validationStatus"),
            calculationProcedure = o.getString("calculationProcedure"),
            sortOrder = o.getInt("sortOrder")
        )
    }

    private fun parseRuleSets(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RuleSetEntity(
            id = o.getLong("id"),
            code = o.getString("code"),
            name = o.getString("name"),
            description = o.getString("description"),
            currentVersion = o.getInt("currentVersion"),
            smnAmount = o.getString("smnAmount"),
            sipCotizacionPct = o.getString("sipCotizacionPct"),
            sipRiesgoComunPct = o.getString("sipRiesgoComunPct"),
            sipSolidarioAseguradoPct = o.getString("sipSolidarioAseguradoPct"),
            sipComisionPct = o.getString("sipComisionPct"),
            ansBracket1Threshold = o.getString("ansBracket1Threshold"),
            ansBracket1Pct = o.getString("ansBracket1Pct"),
            ansBracket2Threshold = o.getString("ansBracket2Threshold"),
            ansBracket2Pct = o.getString("ansBracket2Pct"),
            ansBracket3Threshold = o.getString("ansBracket3Threshold"),
            ansBracket3Pct = o.getString("ansBracket3Pct"),
            rcIvaRatePct = o.getString("rcIvaRatePct"),
            rcIvaMinNonTaxableSmnCount = o.getInt("rcIvaMinNonTaxableSmnCount"),
            rcIvaTaxCreditSmnCount = o.getInt("rcIvaTaxCreditSmnCount"),
            employerCnsPct = o.getString("employerCnsPct"),
            employerRiesgoProfesionalPct = o.getString("employerRiesgoProfesionalPct"),
            employerProviviendaPct = o.getString("employerProviviendaPct"),
            employerSolidarioPatronalPct = o.getString("employerSolidarioPatronalPct"),
            employerMiningExtraPct = o.getString("employerMiningExtraPct"),
            enableMiningExtraForMiningActivity = o.getBoolean("enableMiningExtraForMiningActivity"),
            overtimeDayMultiplier = o.getString("overtimeDayMultiplier"),
            overtimeMonthlyReferenceLimitHours = o.getString("overtimeMonthlyReferenceLimitHours"),
            isActive = o.getBoolean("isActive"),
            createdAt = o.getLong("createdAt"),
            updatedAt = o.getLong("updatedAt")
        )
    }

    private fun parseRuleVersions(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RuleVersionEntity(
            id = o.getLong("id"),
            ruleSetId = o.getLong("ruleSetId"),
            version = o.getInt("version"),
            parameterCode = o.getString("parameterCode"),
            parameterName = o.getString("parameterName"),
            previousValue = o.optStringOrNull("previousValue"),
            newValue = o.getString("newValue"),
            normativeSource = o.getString("normativeSource"),
            normativeArticle = o.getString("normativeArticle"),
            publicationDate = o.getString("publicationDate"),
            effectiveDate = o.getString("effectiveDate"),
            taxBaseDescription = o.getString("taxBaseDescription"),
            applicationConditions = o.getString("applicationConditions"),
            validationStatus = o.getString("validationStatus"),
            changedBy = o.getString("changedBy"),
            changedAt = o.getLong("changedAt")
        )
    }

    private fun parseSnapshots(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        CalculationSnapshotEntity(
            id = o.getLong("id"),
            entryId = o.getLong("entryId"),
            periodId = o.getLong("periodId"),
            workerId = o.getLong("workerId"),
            ruleVersion = o.getInt("ruleVersion"),
            snapshotJson = o.getString("snapshotJson"),
            createdAt = o.getLong("createdAt")
        )
    }

    private fun parseAuditEvents(arr: JSONArray) = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        AuditEventEntity(
            id = o.getLong("id"),
            timestamp = o.getLong("timestamp"),
            eventType = o.getString("eventType"),
            entityType = o.getString("entityType"),
            entityId = o.optLongOrNull("entityId"),
            summary = o.getString("summary"),
            details = o.getString("details"),
            actor = o.getString("actor")
        )
    }
}
