package com.fasting.ketone.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fast_entries")
data class FastEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTime: Long,
    val endTime: Long? = null,
    val note: String = ""
) {
    val durationMillis: Long?
        get() = endTime?.let { it - startTime }

    val isActive: Boolean
        get() = endTime == null
}
