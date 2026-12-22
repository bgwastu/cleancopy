package net.wastu.cleancopy

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CleanCopyApplication : Application() {
    private val maintenance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        maintenance.launch {
            MediaExports.prune(this@CleanCopyApplication)
            MediaSession.prune(this@CleanCopyApplication)
        }
        refreshLinkRules()
    }

    internal fun refreshLinkRules() {
        maintenance.launch { LinkRuleStore.updateIfStale(this@CleanCopyApplication) }
    }
}
