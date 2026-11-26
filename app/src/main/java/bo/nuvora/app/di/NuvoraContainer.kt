package bo.nuvora.app.di

import android.content.Context
import bo.nuvora.app.data.backups.EncryptedBackupManager
import bo.nuvora.app.data.database.NuvoraDatabase
import bo.nuvora.app.data.preferences.UserPreferencesRepository
import bo.nuvora.app.data.repositories.NuvoraRepository
import bo.nuvora.app.domain.engine.NuvoraPayrollEngine

class NuvoraContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: NuvoraDatabase by lazy {
        NuvoraDatabase.create(appContext)
    }

    val payrollEngine: NuvoraPayrollEngine by lazy {
        NuvoraPayrollEngine()
    }

    val repository: NuvoraRepository by lazy {
        NuvoraRepository(database, payrollEngine)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val backupManager: EncryptedBackupManager by lazy {
        EncryptedBackupManager(database)
    }
}
