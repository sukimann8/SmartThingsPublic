package com.fasting.ketone.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.fasting.ketone.data.AppDatabase
import com.fasting.ketone.data.KetoneEntry
import kotlinx.coroutines.launch

class KetoneViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val ketoneDao = db.ketoneDao()

    val allReadings = ketoneDao.getAllReadings()
    val latestReading = ketoneDao.getLatestReading()

    fun addReading(levelMmol: Float, note: String = "") {
        viewModelScope.launch {
            ketoneDao.insert(
                KetoneEntry(
                    timestamp = System.currentTimeMillis(),
                    levelMmol = levelMmol,
                    note = note
                )
            )
        }
    }

    fun deleteReading(entry: KetoneEntry) {
        viewModelScope.launch { ketoneDao.delete(entry) }
    }
}
