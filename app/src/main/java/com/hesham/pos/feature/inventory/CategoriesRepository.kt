package com.hesham.pos.feature.inventory

import com.hesham.pos.core.database.dao.CategoryDao
import com.hesham.pos.core.database.entities.CategoryEntity
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class CategoriesRepository @Inject constructor(
    private val categoryDao: CategoryDao,
) {
    fun observeAll(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    suspend fun create(name: String, imagePath: String?): Long =
        categoryDao.insert(CategoryEntity(name = name, imagePath = imagePath))
}
