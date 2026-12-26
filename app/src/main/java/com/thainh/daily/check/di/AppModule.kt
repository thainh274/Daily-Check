package com.thainh.daily.check.di

import android.content.Context
import androidx.room.Room
import com.thainh.daily.check.core.common.DefaultDispatcherProvider
import com.thainh.daily.check.core.common.DispatcherProvider
import com.thainh.daily.check.core.database.AppDatabase
import com.thainh.daily.check.core.database.dao.CalendarEventDao
import com.thainh.daily.check.core.database.dao.CompanyDao
import com.thainh.daily.check.core.database.dao.JobDao
import com.thainh.daily.check.core.database.dao.LifeDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "daily_check_db"
        ).fallbackToDestructiveMigration(dropAllTables = false).build()
    }

    @Provides
    fun provideCalendarEventDao(db: AppDatabase): CalendarEventDao = db.calendarEventDao()

    @Provides
    fun provideCompanyDao(db: AppDatabase): CompanyDao = db.companyDao()

    @Provides
    fun provideLifeDao(db: AppDatabase): LifeDao = db.lifeDao()

    @Provides
    fun provideJobDao(db: AppDatabase): JobDao = db.jobDao()

    @Provides
    @Singleton
    fun provideDispatchers(): DispatcherProvider = DefaultDispatcherProvider()
}
