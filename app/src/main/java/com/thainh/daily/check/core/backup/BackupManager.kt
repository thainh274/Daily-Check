package com.thainh.daily.check.core.backup

import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.thainh.daily.check.core.database.AppDatabase
import com.thainh.daily.check.core.database.DatabaseSeeder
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
import com.thainh.daily.check.core.datastore.SalaryConfig
import com.thainh.daily.check.core.datastore.SettingsDataStore
import com.thainh.daily.check.core.datastore.WorkShiftConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val calendarEvents: List<CalendarEventEntity>? = emptyList(),
    val attendances: List<AttendanceEntity>? = emptyList(),
    val salaryAdjustments: List<SalaryAdjustmentEntity>? = emptyList(),
    val companyEvents: List<CompanyEventEntity>? = emptyList(),
    val tasks: List<TaskEntity>? = emptyList(),
    val schedules: List<ScheduleEntity>? = emptyList(),
    val timelineEntries: List<TimelineEntryEntity>? = emptyList(),
    val categories: List<CategoryEntity>? = emptyList(),
    val transactions: List<TransactionEntity>? = emptyList(),
    val budgets: List<BudgetEntity>? = emptyList(),
    val jobApplications: List<JobApplicationEntity>? = emptyList(),
    val interviewRounds: List<InterviewRoundEntity>? = emptyList(),
    val jobOffers: List<OfferEntity>? = emptyList(),
    val workShift: WorkShiftConfig? = WorkShiftConfig(),
    val salaryConfig: SalaryConfig? = SalaryConfig()
)

@Singleton
class BackupManager @Inject constructor(
    private val db: AppDatabase,
    private val settingsDataStore: SettingsDataStore,
    private val seeder: DatabaseSeeder
) {
    private val gson = GsonBuilder().setPrettyPrinting().create()
    private val backupMutex = Mutex()

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            val settings = settingsDataStore.getSettingsOnce()
            val payload = BackupPayload(
                calendarEvents = db.calendarEventDao().getAllOnce(),
                attendances = db.companyDao().getAllAttendancesOnce(),
                salaryAdjustments = db.companyDao().getAllAdjustmentsOnce(),
                companyEvents = db.companyDao().getAllCompanyEventsOnce(),
                tasks = db.companyDao().getAllTasksOnce(),
                schedules = db.lifeDao().getAllSchedulesOnce(),
                timelineEntries = db.lifeDao().getAllTimelineOnce(),
                categories = db.lifeDao().getAllCategoriesOnce(),
                transactions = db.lifeDao().getAllTransactionsOnce(),
                budgets = db.lifeDao().getAllBudgetsOnce(),
                jobApplications = db.jobDao().getAllJobsOnce(),
                interviewRounds = db.jobDao().getAllRoundsOnce(),
                jobOffers = db.jobDao().getAllOffersOnce(),
                workShift = settings.workShift,
                salaryConfig = settings.salaryConfig
            )
            gson.toJson(payload)
        }
    }

    suspend fun importJson(json: String) = withContext(Dispatchers.IO) {
        backupMutex.withLock {
            if (json.isBlank()) throw IllegalArgumentException("Empty backup file")
            val payload = parseAndValidate(json)

            val safeCategories = payload.categories.orEmpty()
            val validCategoryIds = safeCategories.map { it.id }.toSet()
            val safeTransactions = payload.transactions.orEmpty().filter { it.categoryId in validCategoryIds }
            val safeJobs = payload.jobApplications.orEmpty()
            val validJobIds = safeJobs.map { it.id }.toSet()
            val safeRounds = payload.interviewRounds.orEmpty().filter { it.jobId in validJobIds }
            val safeOffers = payload.jobOffers.orEmpty().filter { it.jobId in validJobIds }

            db.withTransaction {
                db.calendarEventDao().clearAll()
                db.companyDao().clearAttendances()
                db.companyDao().clearAdjustments()
                db.companyDao().clearCompanyEvents()
                db.companyDao().clearTasks()
                db.lifeDao().clearTransactions()
                db.lifeDao().clearBudgets()
                db.lifeDao().clearCategories()
                db.lifeDao().clearSchedules()
                db.lifeDao().clearTimeline()
                db.jobDao().clearOffers()
                db.jobDao().clearRounds()
                db.jobDao().clearJobs()

                db.calendarEventDao().insertAll(payload.calendarEvents.orEmpty())
                db.companyDao().insertAllAttendances(payload.attendances.orEmpty())
                db.companyDao().insertAllAdjustments(payload.salaryAdjustments.orEmpty())
                db.companyDao().insertAllCompanyEvents(payload.companyEvents.orEmpty())
                db.companyDao().insertAllTasks(payload.tasks.orEmpty())
                db.lifeDao().insertAllSchedules(payload.schedules.orEmpty())
                db.lifeDao().insertAllTimeline(payload.timelineEntries.orEmpty())
                if (safeCategories.isNotEmpty()) {
                    db.lifeDao().insertAllCategories(safeCategories)
                }
                db.lifeDao().insertAllTransactions(safeTransactions)
                db.lifeDao().insertAllBudgets(payload.budgets.orEmpty())
                db.jobDao().insertAllJobs(safeJobs)
                db.jobDao().insertAllRounds(safeRounds)
                db.jobDao().insertAllOffers(safeOffers)
            }

            seeder.seedDefaultsIfNeeded()
            settingsDataStore.saveWorkShift(payload.workShift ?: WorkShiftConfig())
            settingsDataStore.saveSalaryConfig(payload.salaryConfig ?: SalaryConfig())
        }
    }

    companion object {
        fun parseAndValidate(json: String): BackupPayload {
            val gson = GsonBuilder().create()
            val payload = gson.fromJson(json, BackupPayload::class.java)
                ?: throw IllegalArgumentException("Invalid backup JSON")
            if (payload.version < 1) {
                throw IllegalArgumentException("Unsupported backup version: ${payload.version}")
            }
            return payload
        }
    }
}
