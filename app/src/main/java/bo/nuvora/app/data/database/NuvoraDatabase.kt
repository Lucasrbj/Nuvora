package bo.nuvora.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import bo.nuvora.app.data.dao.AuditEventDao
import bo.nuvora.app.data.dao.CalculationSnapshotDao
import bo.nuvora.app.data.dao.ManagementConfigDao
import bo.nuvora.app.data.dao.PayrollEntryDao
import bo.nuvora.app.data.dao.PayrollLineDao
import bo.nuvora.app.data.dao.PayrollPeriodDao
import bo.nuvora.app.data.dao.RuleSetDao
import bo.nuvora.app.data.dao.RuleVersionDao
import bo.nuvora.app.data.dao.WorkerDao
import bo.nuvora.app.data.entities.AuditEventEntity
import bo.nuvora.app.data.entities.CalculationSnapshotEntity
import bo.nuvora.app.data.entities.ManagementConfigEntity
import bo.nuvora.app.data.entities.PayrollEntryEntity
import bo.nuvora.app.data.entities.PayrollLineEntity
import bo.nuvora.app.data.entities.PayrollPeriodEntity
import bo.nuvora.app.data.entities.RuleSetEntity
import bo.nuvora.app.data.entities.RuleVersionEntity
import bo.nuvora.app.data.entities.WorkerEntity

@Database(
    entities = [
        ManagementConfigEntity::class,
        WorkerEntity::class,
        PayrollPeriodEntity::class,
        PayrollEntryEntity::class,
        PayrollLineEntity::class,
        RuleSetEntity::class,
        RuleVersionEntity::class,
        CalculationSnapshotEntity::class,
        AuditEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NuvoraDatabase : RoomDatabase() {
    abstract fun managementConfigDao(): ManagementConfigDao
    abstract fun workerDao(): WorkerDao
    abstract fun payrollPeriodDao(): PayrollPeriodDao
    abstract fun payrollEntryDao(): PayrollEntryDao
    abstract fun payrollLineDao(): PayrollLineDao
    abstract fun ruleSetDao(): RuleSetDao
    abstract fun ruleVersionDao(): RuleVersionDao
    abstract fun calculationSnapshotDao(): CalculationSnapshotDao
    abstract fun auditEventDao(): AuditEventDao

    companion object {
        const val DATABASE_NAME = "nuvora_payroll.db"

        fun create(context: Context): NuvoraDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NuvoraDatabase::class.java,
                DATABASE_NAME
            )
                .fallbackToDestructiveMigration(true)
                .build()
    }
}
