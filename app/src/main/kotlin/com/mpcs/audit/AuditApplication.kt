package com.mpcs.audit

import android.app.Application
import com.mpcs.audit.core.data.repo.AuditRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class AuditApplication : Application() {

    @Inject
    lateinit var repository: AuditRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            // Non-blocking integrity check on launch (Section 15)
            repository.checkDatabaseIntegrity()
        }
    }
}

