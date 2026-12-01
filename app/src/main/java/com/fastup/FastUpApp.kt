package com.fastup

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.fastup.upload.UploadManager
import com.fastup.util.AppLogger
import com.fastup.util.UploadNotificationManager

class FastUpApp : Application() {

    lateinit var uploadManager: UploadManager
        private set

    lateinit var uploadNotificationManager: UploadNotificationManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        AppLogger.init(this)
        createNotificationChannels()
        uploadManager = UploadManager(this)
        uploadNotificationManager = UploadNotificationManager(this)
        uploadNotificationManager.start()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val usbChannel = NotificationChannel(
                CHANNEL_USB_TETHER,
                getString(R.string.channel_usb_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_usb_desc)
                setShowBadge(false)
            }

            val uploadChannel = NotificationChannel(
                CHANNEL_UPLOAD,
                "FastUp Uploads & Live Status",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows live upload progress, camera tethering status and transfer speed on lockscreen"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null) // Silent so continuous progress updates don't make alert sounds
                enableVibration(false)
            }

            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "FastUp Alerts & Issues",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies when camera disconnects, uploads fail, or server/storage issues occur"
                setShowBadge(true)
                enableVibration(true)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(usbChannel)
            notificationManager?.createNotificationChannel(uploadChannel)
            notificationManager?.createNotificationChannel(alertsChannel)
        }
    }

    companion object {
        const val CHANNEL_USB_TETHER = "fastup_usb_tether"
        const val CHANNEL_UPLOAD = "fastup_live_activity"
        const val CHANNEL_ALERTS = "fastup_alerts"

        lateinit var instance: FastUpApp
            private set
    }
}
