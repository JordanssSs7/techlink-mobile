package com.techlink.tecsup.data.llamada

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.techlink.tecsup.R

// Android exige un servicio en primer plano, con su aviso visible, mientras la app captura la pantalla (compartir pantalla).
// Se inicia justo antes de empezar a capturar y se detiene al dejar de compartir.
class CapturaPantallaService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CANAL, "Pantalla compartida", NotificationManager.IMPORTANCE_LOW))
        val aviso = Notification.Builder(this, CANAL)
            .setSmallIcon(R.drawable.logo_techlink)
            .setContentTitle("TechLink")
            .setContentText("Estás compartiendo tu pantalla en la sesión")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(ID_AVISO, aviso, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(ID_AVISO, aviso)
        }
        return START_NOT_STICKY
    }

    private companion object {
        const val CANAL = "pantalla_compartida"
        const val ID_AVISO = 4107
    }
}
