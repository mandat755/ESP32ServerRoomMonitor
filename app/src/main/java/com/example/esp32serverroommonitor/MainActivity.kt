package com.example.esp32serverroommonitor

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.esp32serverroommonitor.ui.theme.ESP32ServerRoomMonitorTheme
import com.google.firebase.database.*

class MainActivity : ComponentActivity() {

    private lateinit var database: DatabaseReference
    private lateinit var requestPermissionLauncher: ActivityResultLauncher<String>

    private val CHANNEL_ID = "motion_channel"
    private val NOTIFICATION_ID = 101
    var isFirstData = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()
        setupPermissionRequest()

        // Запит дозволу на сповіщення для Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this, Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        var sensorData by mutableStateOf(SensorData())

        database = FirebaseDatabase.getInstance().getReference("esp32")
        database.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val newData = SensorData(
                    temperature = snapshot.child("temperature").getValue(Double::class.java) ?: 0.0,
                    humidity = snapshot.child("humidity").getValue(Double::class.java) ?: 0.0,
                    lux = snapshot.child("lux").getValue(Double::class.java) ?: 0.0,
                    motion = snapshot.child("motion").getValue(Boolean::class.java) ?: false
                )

                if (isFirstData) {
                    if (newData.motion) showNotification()
                    isFirstData = false
                } else {
                    if (newData.motion && !sensorData.motion) showNotification()
                }


                sensorData = newData
            }

            override fun onCancelled(error: DatabaseError) {}
        })

        setContent {
            ESP32ServerRoomMonitorTheme {
                SensorStatusScreen(sensorData)
            }
        }
    }

    private fun setupPermissionRequest() {
        requestPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            // Можна показати тост або лог
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Motion Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Сповіщення про рух від ESP32"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun showNotification() {
        // Перевірка дозволу перед показом сповіщення
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                return  // Вийти — не показувати сповіщення без дозволу
            }
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("🚨 Рух виявлено!")
            .setContentText("ESP32 зафіксував рух. Перевір приміщення.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        with(NotificationManagerCompat.from(this)) {
            notify(NOTIFICATION_ID, builder.build())
        }
    }

}

@Composable
fun SensorStatusScreen(data: SensorData) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(text = "🌡 Температура: ${data.temperature}°C", fontSize = 20.sp)
        Text(text = "💧 Вологість: ${data.humidity}%", fontSize = 20.sp)
        Text(text = "💡 Освітленість: ${data.lux} lx", fontSize = 20.sp)
        Text(
            text = "🚶 Рух: ${if (data.motion) "Виявлено!" else "Відсутній"}",
            fontSize = 22.sp,
            color = if (data.motion) Color.Red else Color.Gray
        )
    }
}