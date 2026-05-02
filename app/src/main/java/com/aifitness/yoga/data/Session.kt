package com.aifitness.yoga.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val date: Long,
    val exerciseType: String = "Squats",
    val repCount: Int,
    val durationSeconds: Int,
    val accuracyScore: Int,
    val calories: Int = 0
)
