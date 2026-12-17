package com.achinthas.screencut

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AppLimitDao {

    @Query("""
    SELECT * FROM app_limits
    WHERE packageName = :packageName
    AND limitType = :limitType
    LIMIT 1
""")
    suspend fun findExistingLimit(
        packageName: String,
        limitType: LimitType
    ): AppLimitEntity?

    @Upsert
    suspend fun upsertAppLimit(entity: AppLimitEntity)

    @Transaction
    suspend fun saveOrUpdateAppLimits(
        entities: List<AppLimitEntity>
    ) {
        entities.forEach { newEntity ->

            val existing = findExistingLimit(
                packageName = newEntity.packageName,
                limitType = newEntity.limitType
            )

            upsertAppLimit(
                newEntity.copy(
                    id = existing?.id ?: 0L
                )
            )
        }
    }

    @Query("SELECT * FROM app_limits ORDER BY id DESC")
    fun getAllLimits(): Flow<List<AppLimitEntity>>

    @Update
    suspend fun updateLimit(limit: AppLimitEntity)

    @Query("SELECT * FROM app_limits WHERE id = :id")
    suspend fun getSelectedLimit(id: Long): AppLimitEntity?

    @Query("DELETE FROM app_limits WHERE id = :id")
    suspend fun deleteById(id: Long?)

    @Query("SELECT * FROM app_limits WHERE packageName = :pkg AND isEnabled = 1")
    fun observeEnabledLimitsForPackage(pkg: String): Flow<List<AppLimitEntity>>

}
