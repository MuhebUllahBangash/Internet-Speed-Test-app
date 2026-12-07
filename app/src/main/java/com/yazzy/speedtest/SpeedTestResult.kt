package com.yazzy.speedtest

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_test_results")
data class SpeedTestResult(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val downloadSpeed: Double,
    val uploadSpeed: Double,
    val ping: Int,
    val jitter: Int,
    val date: Long = System.currentTimeMillis()
)
