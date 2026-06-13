package com.fasting.ketone.data

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface FastDao {
    @Query("SELECT * FROM fast_entries ORDER BY startTime DESC")
    fun getAllFasts(): LiveData<List<FastEntry>>

    @Query("SELECT * FROM fast_entries WHERE endTime IS NULL LIMIT 1")
    fun getActiveFast(): LiveData<FastEntry?>

    @Query("SELECT * FROM fast_entries WHERE endTime IS NULL LIMIT 1")
    suspend fun getActiveFastOnce(): FastEntry?

    @Insert
    suspend fun insert(fast: FastEntry): Long

    @Update
    suspend fun update(fast: FastEntry)

    @Delete
    suspend fun delete(fast: FastEntry)
}
