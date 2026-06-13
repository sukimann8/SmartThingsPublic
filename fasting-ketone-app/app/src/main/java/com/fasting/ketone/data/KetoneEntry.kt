package com.fasting.ketone.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ketone_entries")
data class KetoneEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val levelMmol: Float,
    val note: String = ""
) {
    val zone: KetoneZone
        get() = when {
            levelMmol < 0.5f -> KetoneZone.NONE
            levelMmol < 1.5f -> KetoneZone.LOW
            levelMmol < 3.0f -> KetoneZone.OPTIMAL
            levelMmol < 5.0f -> KetoneZone.HIGH
            else -> KetoneZone.VERY_HIGH
        }
}

enum class KetoneZone(val label: String, val colorRes: Int) {
    NONE("No Ketosis", android.R.color.holo_red_light),
    LOW("Light Ketosis", android.R.color.holo_orange_light),
    OPTIMAL("Optimal Ketosis", android.R.color.holo_green_light),
    HIGH("High Ketosis", android.R.color.holo_blue_light),
    VERY_HIGH("Very High", android.R.color.holo_purple)
}
