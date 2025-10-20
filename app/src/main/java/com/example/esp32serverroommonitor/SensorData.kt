package com.example.esp32serverroommonitor

data class SensorData(
    val temperature: Double = 0.0,
    val humidity: Double = 0.0,
    val lux: Double = 0.0,
    val motion: Boolean = false
)