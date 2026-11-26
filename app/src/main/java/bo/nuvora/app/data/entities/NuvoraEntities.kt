package bo.nuvora.app.data.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "management_configs")
data class ManagementConfigEntity(
    @PrimaryKey val year: Int,
    val companyName: String,
    val companyClassification: String,
    val economicActivity: String,
    val isActive: Boolean,
    val isClosed: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "workers",
    indices = [Index(value = ["documentId"], unique = true)]
)
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fullName: String,
    val documentId: String,
    val hireDateIso: String,
    val basicSalary: String,
    val workerType: String,
    val companyClassification: String,
    val economicActivity: String,
    val workShiftType: String,
    val status: String,
    val retirementDateIso: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "payroll_periods",
    foreignKeys = [
        ForeignKey(
            entity = ManagementConfigEntity::class,
            parentColumns = ["year"],
            childColumns = ["managementYear"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["managementYear", "month"], unique = true)
    ]
)
data class PayrollPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val managementYear: Int,
    val month: Int,
    val status: String,
    val closedAt: Long? = null,
    val reopenReason: String? = null,
    val updatedAt: Long
)

@Entity(
    tableName = "payroll_entries",
    foreignKeys = [
        ForeignKey(
            entity = PayrollPeriodEntity::class,
            parentColumns = ["id"],
            childColumns = ["periodId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WorkerEntity::class,
            parentColumns = ["id"],
            childColumns = ["workerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["periodId", "workerId"], unique = true),
        Index(value = ["workerId"])
    ]
)
data class PayrollEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val periodId: Long,
    val workerId: Long,
    val workedDays: Int,
    val unpaidAbsenceDays: Int,
    val overtimeDayHours: String,
    val nightHours: String,
    val holidayHours: String,
    val sundayHours: String,
    val otherTaxableIncome: String,
    val allowancesViaticos: String,
    val advances: String,
    val authorizedDeductions: String,
    val rcIvaForm110TaxCredit: String,
    val rcIvaPriorBalance: String,
    val usedVacationDays: String,
    val lastThreeMonthsAvgSalary: String?,
    val earnedBasicSalary: String,
    val seniorityYears: Int,
    val seniorityPercentage: String,
    val seniorityBonus: String,
    val overtimeDayAmount: String,
    val totalGanado: String,
    val sipTotal: String,
    val ansTotal: String,
    val rcIvaNetPayable: String,
    val rcIvaNewCarryForwardBalance: String,
    val otherDeductionsTotal: String,
    val totalLaborDeductions: String,
    val netPayable: String,
    val employerChargesTotal: String,
    val aguinaldoProvision: String,
    val indemnizacionProvision: String,
    val provisionsTotal: String,
    val directEmployerCost: String,
    val totalEmployerCost: String,
    val vacationAnnualDays: Int,
    val vacationPendingDays: String,
    val hasPendingReview: Boolean,
    val pendingReviewReasonsJson: String,
    val validationWarningsJson: String,
    val ruleVersionUsed: Int,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "payroll_lines",
    foreignKeys = [
        ForeignKey(
            entity = PayrollEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class PayrollLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryId: Long,
    val code: String,
    val category: String,
    val name: String,
    val taxableBase: String,
    val percentageOrRate: String,
    val formulaDescription: String,
    val amount: String,
    val normativeSource: String,
    val normativeReference: String,
    val validationStatus: String,
    val calculationProcedure: String,
    val sortOrder: Int
)

@Entity(
    tableName = "rule_sets",
    indices = [Index(value = ["code"], unique = true)]
)
data class RuleSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val code: String,
    val name: String,
    val description: String,
    val currentVersion: Int,
    val smnAmount: String,
    val sipCotizacionPct: String,
    val sipRiesgoComunPct: String,
    val sipSolidarioAseguradoPct: String,
    val sipComisionPct: String,
    val ansBracket1Threshold: String,
    val ansBracket1Pct: String,
    val ansBracket2Threshold: String,
    val ansBracket2Pct: String,
    val ansBracket3Threshold: String,
    val ansBracket3Pct: String,
    val rcIvaRatePct: String,
    val rcIvaMinNonTaxableSmnCount: Int,
    val rcIvaTaxCreditSmnCount: Int,
    val employerCnsPct: String,
    val employerRiesgoProfesionalPct: String,
    val employerProviviendaPct: String,
    val employerSolidarioPatronalPct: String,
    val employerMiningExtraPct: String,
    val enableMiningExtraForMiningActivity: Boolean,
    val overtimeDayMultiplier: String,
    val overtimeMonthlyReferenceLimitHours: String,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "rule_versions",
    foreignKeys = [
        ForeignKey(
            entity = RuleSetEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleSetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ruleSetId"])]
)
data class RuleVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val ruleSetId: Long,
    val version: Int,
    val parameterCode: String,
    val parameterName: String,
    val previousValue: String?,
    val newValue: String,
    val normativeSource: String,
    val normativeArticle: String,
    val publicationDate: String,
    val effectiveDate: String,
    val taxBaseDescription: String,
    val applicationConditions: String,
    val validationStatus: String,
    val changedBy: String,
    val changedAt: Long
)

@Entity(
    tableName = "calculation_snapshots",
    foreignKeys = [
        ForeignKey(
            entity = PayrollEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"])]
)
data class CalculationSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryId: Long,
    val periodId: Long,
    val workerId: Long,
    val ruleVersion: Int,
    val snapshotJson: String,
    val createdAt: Long
)

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val eventType: String,
    val entityType: String,
    val entityId: Long? = null,
    val summary: String,
    val details: String,
    val actor: String
)
