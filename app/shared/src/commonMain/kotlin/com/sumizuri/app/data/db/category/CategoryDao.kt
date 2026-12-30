package com.sumizuri.app.data.db.category

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT categoryId, COUNT(*) AS titles FROM title_category GROUP BY categoryId")
    fun observeCounts(): Flow<List<CategoryCount>>

    @Query("SELECT titleId, categoryId FROM title_category")
    fun observeMemberships(): Flow<List<Membership>>

    @Query("SELECT titleId, categoryId FROM title_category")
    suspend fun memberships(): List<Membership>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM category")
    suspend fun lastOrder(): Int

    @Query("SELECT * FROM category ORDER BY sortOrder, id")
    suspend fun all(): List<CategoryEntity>

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Query("UPDATE category SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE category SET sortOrder = :order WHERE id = :id")
    suspend fun setOrder(id: Long, order: Int)

    @Query("UPDATE category SET excludeFromUpdate = :exclude WHERE id = :id")
    suspend fun setExcluded(id: Long, exclude: Boolean)

    @Query("UPDATE category SET adult = :adult WHERE id = :id")
    suspend fun setAdult(id: Long, adult: Boolean)

    @Query(
        "UPDATE category SET sortField = :sortField, sortAscending = :ascending, thenField = :thenField, thenAscending = :thenAscending, statusFilter = :status WHERE id = :id",
    )
    suspend fun setRule(
        id: Long,
        sortField: Int?,
        ascending: Boolean,
        thenField: Int?,
        thenAscending: Boolean,
        status: Int,
    )

    @Query("UPDATE category SET kind = :kind WHERE id = :id")
    suspend fun setKind(id: Long, kind: Int)

    @Query("UPDATE category SET conditions = :conditions, matchAll = :matchAll WHERE id = :id")
    suspend fun setConditions(id: Long, conditions: String, matchAll: Boolean)

    // The rules of a shelf. One that is never checked is marked as left out too, as older versions and backups know it.
    @Query("UPDATE category SET rules = :rules, excludeFromUpdate = :exclude WHERE id = :id")
    suspend fun setRules(id: Long, rules: String, exclude: Boolean)

    @Query("UPDATE category SET icon = :icon, hidden = :hidden, most = :most WHERE id = :id")
    suspend fun setLook(id: Long, icon: String, hidden: Boolean, most: Int)

    @Query("DELETE FROM category WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT titleId FROM title_category WHERE categoryId = :categoryId")
    suspend fun titlesOn(categoryId: Long): List<Long>

    @Query("SELECT categoryId FROM title_category WHERE titleId = :titleId")
    suspend fun categoriesOf(titleId: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAll(rows: List<TitleCategoryEntity>)

    @Query("DELETE FROM title_category WHERE titleId IN (:titleIds) AND categoryId IN (:categoryIds)")
    suspend fun removeFrom(titleIds: List<Long>, categoryIds: List<Long>)
}
