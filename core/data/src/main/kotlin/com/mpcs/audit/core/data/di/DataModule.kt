package com.mpcs.audit.core.data.di

import android.content.Context
import androidx.room.Room
import com.mpcs.audit.core.data.db.AuditDatabase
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
        ).addMigrations(AuditDatabase.MIGRATION_1_2).build()
    }
}
