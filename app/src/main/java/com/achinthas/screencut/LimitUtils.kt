package com.achinthas.screencut

import java.time.LocalTime
import java.time.DayOfWeek

// Day mask -> Mo=1, Tu=2, We=4, Th=8, Fr=16, Sa=32, Su=64
val DAY_ORDER = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

fun daysMask(selectedDays: Set<String>): Int =
    DAY_ORDER.foldIndexed(0) { i, acc, d ->
        if (d in selectedDays) acc or (1 shl i) else acc
    }

fun decodeDayMaskToLabels(mask: Int): Set<String> =
    DAY_ORDER.filterIndexed { i, _ -> (mask and (1 shl i)) != 0 }.toSet()

const val ALL_DAY_END_MS = 86_399_000L

fun LocalTime.toMillis(): Long = this.toSecondOfDay() * 1000L

fun Long.toLocalTime(): LocalTime =
    LocalTime.ofSecondOfDay((this / 1000).coerceIn(0L, 86_399L))



/** mask == 0 is treated as "every day" so a rule with no days never silently disappears. */
fun isDayInMask(mask: Int, day: DayOfWeek): Boolean =
    mask == 0 || (mask and (1 shl (day.value - 1))) != 0

