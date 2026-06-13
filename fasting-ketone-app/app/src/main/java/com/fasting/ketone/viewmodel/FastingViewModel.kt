package com.fasting.ketone.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.fasting.ketone.data.AppDatabase
import com.fasting.ketone.data.FastEntry
import kotlinx.coroutines.launch

class FastingViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val fastDao = db.fastDao()

    val allFasts = fastDao.getAllFasts()
    val activeFast = fastDao.getActiveFast()

    // Elapsed time ticker updated every second by the fragment
    private val _elapsedSeconds = MutableLiveData(0L)
    val elapsedSeconds: LiveData<Long> = _elapsedSeconds

    fun startFast() {
        viewModelScope.launch {
            // End any currently active fast first
            fastDao.getActiveFastOnce()?.let {
                fastDao.update(it.copy(endTime = System.currentTimeMillis()))
            }
            fastDao.insert(FastEntry(startTime = System.currentTimeMillis()))
        }
    }

    fun stopFast() {
        viewModelScope.launch {
            fastDao.getActiveFastOnce()?.let {
                fastDao.update(it.copy(endTime = System.currentTimeMillis()))
            }
        }
    }

    fun deleteFast(fast: FastEntry) {
        viewModelScope.launch { fastDao.delete(fast) }
    }

    fun tick(startTime: Long) {
        _elapsedSeconds.value = (System.currentTimeMillis() - startTime) / 1000
    }
}
