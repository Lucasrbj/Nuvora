package bo.nuvora.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.CalculationSnapshotEntity
import bo.nuvora.app.data.entities.ManagementConfigEntity
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.PayrollPeriodEntity
import bo.nuvora.app.data.entities.RuleSetEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.data.entities.WorkerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ManagementConfigDao {
    @Query("SELECT * FROM management_configs ORDER BY year DESC")
    fun observeAll(): Flow<List<ManagementConfigEntity>>

    @Query("SELECT * FROM management_configs ORDER BY year DESC")
    suspend fun getAllOnce(): List<ManagementConfigEntity>

    @Query("SELECT * FROM management_configs WHERE year = :year LIMIT 1")
    fun observeByYear(year: Int): Flow<ManagementConfigEntity?>

    @Query("SELECT * FROM management_configs WHERE year = :year LIMIT 1")
    suspend fun getByYear(year: Int): ManagementConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: ManagementConfigEntity)

    @Query("UPDATE management_configs SET isActive = (year = :year)")
    suspend fun setActiveYear(year: Int)

    @Query("DELETE FROM management_configs")
    suspend fun deleteAll()
}

@Dao
interface WorkerDao {
    @Query("SELECT * FROM workers ORDER BY fullName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers ORDER BY fullName COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<WorkerEntity>

    @Query("SELECT * FROM workers WHERE status = 'ACTIVO' ORDER BY fullName COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorkerEntity?

    @Query("SELECT * FROM workers WHERE UPPER(TRIM(documentId)) = UPPER(TRIM(:docId)) LIMIT 1")
    suspend fun findByDocumentId(docId: String): WorkerEntity?

    @Query("SELECT COUNT(*) FROM payroll_entries WHERE workerId = :workerId")
    suspend fun countPayrollEntriesForWorker(workerId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(worker: WorkerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(workers: List<WorkerEntity>)

    @Update
    suspend fun update(worker: WorkerEntity)

    @Query("DELETE FROM workers")
    suspend fun deleteAll()
}

@Dao
interface PayrollPeriodDao {
    @Query("SELECT * FROM payroll_periods WHERE managementYear = :year ORDER BY month ASC")
    fun observeByYear(year: Int): Flow<List<PayrollPeriodEntity>>

    @Query("SELECT * FROM payroll_periods ORDER BY managementYear ASC, month ASC")
    suspend fun getAllOnce(): List<PayrollPeriodEntity>

    @Query("SELECT * FROM payroll_periods WHERE managementYear = :year AND month = :month LIMIT 1")
    suspend fun getByYearAndMonth(year: Int, month: Int): PayrollPeriodEntity?

    @Query("SELECT * FROM payroll_periods WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PayrollPeriodEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(period: PayrollPeriodEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(periods: List<PayrollPeriodEntity>)

    @Update
    suspend fun update(period: PayrollPeriodEntity)

    @Query("DELETE FROM payroll_periods")
    suspend fun deleteAll()
}

@Dao
interface PayrollEntryDao {
    @Query("SELECT * FROM payroll_entries WHERE periodId = :periodId ORDER BY updatedAt DESC")
    fun observeByPeriod(periodId: Long): Flow<List<PayrollEntryEntity>>

    @Query("SELECT * FROM payroll_entries")
    suspend fun getAllOnce(): List<PayrollEntryEntity>

    @Query("""
        SELECT e.* FROM payroll_entries e
        INNER JOIN payroll_periods p ON e.periodId = p.id
        WHERE p.managementYear = :year
    """)
    fun observeByYear(year: Int): Flow<List<PayrollEntryEntity>>

    @Query("SELECT * FROM payroll_entries WHERE periodId = :periodId")
    suspend fun getByPeriodOnce(periodId: Long): List<PayrollEntryEntity>

    @Query("SELECT * FROM payroll_entries WHERE periodId = :periodId AND workerId = :workerId LIMIT 1")
    suspend fun getByPeriodAndWorker(periodId: Long, workerId: Long): PayrollEntryEntity?

    @Query("SELECT * FROM payroll_entries WHERE id = :entryId LIMIT 1")
    suspend fun getById(entryId: Long): PayrollEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PayrollEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<PayrollEntryEntity>)

    @Query("DELETE FROM payroll_entries WHERE id = :entryId")
    suspend fun deleteById(entryId: Long)

    @Query("DELETE FROM payroll_entries")
    suspend fun deleteAll()
}

@Dao
interface PayrollLineDao {
    @Query("SELECT * FROM payroll_lines WHERE entryId = :entryId ORDER BY sortOrder ASC")
    fun observeByEntry(entryId: Long): Flow<List<PayrollLineEntity>>

    @Query("SELECT * FROM payroll_lines WHERE entryId = :entryId ORDER BY sortOrder ASC")
    suspend fun getByEntryOnce(entryId: Long): List<PayrollLineEntity>

    @Query("SELECT * FROM payroll_lines ORDER BY entryId ASC, sortOrder ASC")
    suspend fun getAllOnce(): List<PayrollLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(lines: List<PayrollLineEntity>)

    @Query("DELETE FROM payroll_lines WHERE entryId = :entryId")
    suspend fun deleteByEntry(entryId: Long)

    @Query("DELETE FROM payroll_lines")
    suspend fun deleteAll()
}

@Dao
interface RuleSetDao {
    @Query("SELECT * FROM rule_sets WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<RuleSetEntity?>

    @Query("SELECT * FROM rule_sets WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOnce(): RuleSetEntity?

    @Query("SELECT * FROM rule_sets")
    suspend fun getAllOnce(): List<RuleSetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(ruleSet: RuleSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(ruleSets: List<RuleSetEntity>)

    @Query("DELETE FROM rule_sets")
    suspend fun deleteAll()
}

@Dao
interface RuleVersionDao {
    @Query("SELECT * FROM rule_versions ORDER BY changedAt DESC, id DESC")
    fun observeAll(): Flow<List<RuleVersionEntity>>

    @Query("SELECT * FROM rule_versions ORDER BY changedAt DESC, id DESC")
    suspend fun getAllOnce(): List<RuleVersionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(version: RuleVersionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(versions: List<RuleVersionEntity>)

    @Query("DELETE FROM rule_versions")
    suspend fun deleteAll()
}

@Dao
interface CalculationSnapshotDao {
    @Query("SELECT * FROM calculation_snapshots WHERE entryId = :entryId ORDER BY createdAt DESC")
    fun observeByEntry(entryId: Long): Flow<List<CalculationSnapshotEntity>>

    @Query("SELECT * FROM calculation_snapshots ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<CalculationSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(snapshot: CalculationSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<CalculationSnapshotEntity>)

    @Query("DELETE FROM calculation_snapshots")
    suspend fun deleteAll()
}

@Dao
interface AuditEventDao {
    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<AuditEventEntity>>

    @Query("SELECT * FROM audit_events ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(): List<AuditEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: AuditEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<AuditEventEntity>)

    @Query("DELETE FROM audit_events")
    suspend fun deleteAll()
}
