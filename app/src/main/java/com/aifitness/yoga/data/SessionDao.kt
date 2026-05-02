package com.aifitness.yoga.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY date DESC")
    suspend fun getAllSessions(): List<Session>

    @Insert
    suspend fun insertSession(session: Session)
}
