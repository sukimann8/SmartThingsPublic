package com.fasting.ketone.data

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface KetoneDao {
    @Query("SELECT * FROM ketone_entries ORDER BY timestamp DESC")
    fun getAllReadings(): LiveData<List<KetoneEntry>>

    @Query("SELECT * FROM ketone_entries ORDER BY timestamp DESC LIMIT 1")
    fun getLatestReading(): LiveData<KetoneEntry?>

    @Insert
    suspend fun insert(entry: KetoneEntry): Long

    @Delete
    suspend fun delete(entry: KetoneEntry)
}
