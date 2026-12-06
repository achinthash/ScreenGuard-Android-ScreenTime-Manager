package com.achinthas.screencut

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LimitType { BLOCK_PERMANENT, BLOCK_SCHEDULE, USAGE_LIMIT, VARIABLE_SESSION }

@Entity(
    tableName = "app_limits",
    indices = [
        Index(value = ["packageName", "limitType"], unique = true)
    ]
)

data class AppLimitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,

    val packageName: String,
    val limitType: LimitType,
    val isEnabled: Boolean = true,

    // using bitmasks here
    // usages ->  BLOCK_SCHEDULE, USAGE_LIMIT, VARIABLE_SESSION
    val dayOfWeek: Int = 0,

    //  only usages ->  BLOCK_SCHEDULE
    val startTime: Long? = null,
    val endTime: Long? = null,

    //  only usages ->  USAGE_LIMIT
    val dailyQuotaMs: Long? = null,

    //  only usages ->  VARIABLE_SESSION
    val maxUsageWindowMs: Long? = null,
    val cooldownDurationMs: Long? = null
)
