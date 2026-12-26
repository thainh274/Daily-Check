package com.thainh.daily.check.core.database

import com.thainh.daily.check.core.database.dao.LifeDao
import com.thainh.daily.check.core.database.entity.CategoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DatabaseSeeder @Inject constructor(
    private val lifeDao: LifeDao
) {
    private val seedMutex = Mutex()

    suspend fun seedDefaultsIfNeeded() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            if (lifeDao.countCategories() > 0) return@withLock
            val defaults = listOf(
                CategoryEntity(name = "Ăn uống", iconKey = "food", colorHex = "#EF4444", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Di chuyển", iconKey = "transport", colorHex = "#3B82F6", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Nhà ở & Hoá đơn", iconKey = "home", colorHex = "#8B5CF6", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Mua sắm", iconKey = "shopping", colorHex = "#EC4899", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Học tập", iconKey = "study", colorHex = "#0EA5E9", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Giải trí", iconKey = "fun", colorHex = "#F59E0B", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Sức khoẻ", iconKey = "health", colorHex = "#10B981", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Chi khác", iconKey = "other", colorHex = "#64748B", type = "EXPENSE", isDefault = true),
                CategoryEntity(name = "Lương", iconKey = "salary", colorHex = "#16A34A", type = "INCOME", isDefault = true),
                CategoryEntity(name = "Thưởng", iconKey = "bonus", colorHex = "#14B8A6", type = "INCOME", isDefault = true),
                CategoryEntity(name = "Làm thêm", iconKey = "freelance", colorHex = "#6366F1", type = "INCOME", isDefault = true),
                CategoryEntity(name = "Thu khác", iconKey = "other_in", colorHex = "#84CC16", type = "INCOME", isDefault = true)
            )
            lifeDao.insertAllCategories(defaults)
        }
    }
}
