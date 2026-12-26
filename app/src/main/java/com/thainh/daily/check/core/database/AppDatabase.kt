package com.thainh.daily.check.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.thainh.daily.check.core.database.dao.CalendarEventDao
import com.thainh.daily.check.core.database.dao.CompanyDao
import com.thainh.daily.check.core.database.dao.JobDao
import com.thainh.daily.check.core.database.dao.LifeDao
import com.thainh.daily.check.core.database.entity.AttendanceEntity
import com.thainh.daily.check.core.database.entity.BudgetEntity
import com.thainh.daily.check.core.database.entity.CalendarEventEntity
import com.thainh.daily.check.core.database.entity.CategoryEntity
import com.thainh.daily.check.core.database.entity.CompanyEventEntity
import com.thainh.daily.check.core.database.entity.InterviewRoundEntity
import com.thainh.daily.check.core.database.entity.JobApplicationEntity
import com.thainh.daily.check.core.database.entity.OfferEntity
import com.thainh.daily.check.core.database.entity.SalaryAdjustmentEntity
import com.thainh.daily.check.core.database.entity.ScheduleEntity
import com.thainh.daily.check.core.database.entity.TaskEntity
import com.thainh.daily.check.core.database.entity.TimelineEntryEntity
import com.thainh.daily.check.core.database.entity.TransactionEntity

@Database(
    entities = [
        CalendarEventEntity::class,
        AttendanceEntity::class,
        SalaryAdjustmentEntity::class,
        CompanyEventEntity::class,
        TaskEntity::class,
        ScheduleEntity::class,
        TimelineEntryEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        JobApplicationEntity::class,
        InterviewRoundEntity::class,
        OfferEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun companyDao(): CompanyDao
    abstract fun lifeDao(): LifeDao
    abstract fun jobDao(): JobDao
}
