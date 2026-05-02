package com.aifitness.yoga.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.aifitness.yoga.data.SessionDao

class YogaViewModelFactory(private val sessionDao: SessionDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(YogaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return YogaViewModel(sessionDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
