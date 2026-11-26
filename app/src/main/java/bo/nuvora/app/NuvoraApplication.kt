package bo.nuvora.app

import android.app.Application
import bo.nuvora.app.di.NuvoraContainer

class NuvoraApplication : Application() {
    lateinit var container: NuvoraContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = NuvoraContainer(this)
    }
}
