package com.mpcs.audit.core.data.di

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mpcs.audit.core.data.db.AuditDatabase
import com.mpcs.audit.core.data.security.AndroidKeyStorePinProtector
import com.mpcs.audit.core.data.security.BuildSecurityConfig
import com.mpcs.audit.core.data.security.PinKeyProtector
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideAuditDatabase(@ApplicationContext context: Context): AuditDatabase {
        return Room.databaseBuilder(
            context,
            AuditDatabase::class.java,
            "mpcs_audit.db",
        ).setJournalMode(
            RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING,
        ).addCallback(
            object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    // Use query().close() because PRAGMAs such as busy_timeout return a result row in Android SQLite/Robolectric.
                    listOf(
                        "PRAGMA synchronous = NORMAL",
                        "PRAGMA temp_store = MEMORY",
                        "PRAGMA cache_size = -16384",
                        "PRAGMA busy_timeout = 5000",
                    ).forEach { pragma ->
                        runCatching { db.query(pragma).close() }
                    }
                }
            },
        ).addMigrations(
            AuditDatabase.MIGRATION_1_2,
            AuditDatabase.MIGRATION_2_3,
            AuditDatabase.MIGRATION_3_4,
            AuditDatabase.MIGRATION_4_5,
            AuditDatabase.MIGRATION_5_6,
        ).build()
    }

    @Provides
    @Singleton
    fun providePinKeyProtector(): PinKeyProtector = AndroidKeyStorePinProtector

    @Provides
    @Singleton
    fun provideBuildSecurityConfig(@ApplicationContext context: Context): BuildSecurityConfig =
        BuildSecurityConfig(
            isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
        )
}
