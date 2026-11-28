package com.eddie.blefinder

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

const val COMPANY_ID = 0xFFFF
val PHONE_TAG = "EDDIE-PHONE".toByteArray()
val LAPTOP_TAG = "EDDIE-LAPTOP".toByteArray()

/** Keeps broadcasting the phone beacon even when the screen is off. */
class BeaconService : Service() {
    private var advertiser: BluetoothLeAdvertiser? = null
    private val callback = object : AdvertiseCallback() {}

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("beacon", "Phone beacon", NotificationManager.IMPORTANCE_LOW))
        val notif = Notification.Builder(this, "beacon")
            .setContentTitle("BLE Finder")
            .setContentText("Broadcasting phone beacon")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(1, notif)
        }

        advertiser = getSystemService(BluetoothManager::class.java)
            ?.adapter?.bluetoothLeAdvertiser
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(false)
            .build()
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addManufacturerData(COMPANY_ID, PHONE_TAG)
            .build()
        advertiser?.startAdvertising(settings, data, callback)
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        advertiser?.stopAdvertising(callback)
        super.onDestroy()
    }
}
