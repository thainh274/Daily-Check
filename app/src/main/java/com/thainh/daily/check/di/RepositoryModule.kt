package com.thainh.daily.check.di

import com.thainh.daily.check.feature.calendar.data.repository.CalendarRepositoryImpl
import com.thainh.daily.check.feature.calendar.domain.repository.CalendarRepository
import com.thainh.daily.check.feature.company.data.repository.CompanyRepositoryImpl
import com.thainh.daily.check.feature.company.domain.repository.CompanyRepository
import com.thainh.daily.check.feature.job.data.repository.JobRepositoryImpl
import com.thainh.daily.check.feature.job.domain.repository.JobRepository
import com.thainh.daily.check.feature.life.data.repository.LifeRepositoryImpl
import com.thainh.daily.check.feature.life.domain.repository.LifeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCalendarRepository(impl: CalendarRepositoryImpl): CalendarRepository

    @Binds
    @Singleton
    abstract fun bindCompanyRepository(impl: CompanyRepositoryImpl): CompanyRepository

    @Binds
    @Singleton
    abstract fun bindLifeRepository(impl: LifeRepositoryImpl): LifeRepository

    @Binds
    @Singleton
    abstract fun bindJobRepository(impl: JobRepositoryImpl): JobRepository
}
