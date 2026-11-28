package com.eddie.blefinder

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlin.math.pow

class MainActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private val rssis = ArrayDeque<Int>()
    private var lastSeen = 0L
    private var scanning = false
    private var txAt1m = -59
    private val pathLoss = 2.5
    private val tone = ToneGenerator(AudioManager.STREAM_ALARM, 100)

    private lateinit var info: TextView
    private lateinit var bar: ProgressBar
    private lateinit var scanBtn: Button

    private val scanCb = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            rssis.addLast(result.rssi)
            if (rssis.size > 8) rssis.removeFirst()
            lastSeen = SystemClock.elapsedRealtime()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        txAt1m = getPreferences(MODE_PRIVATE).getInt("tx", -59)

        val pad = (24 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val beacon = Switch(this).apply {
            text = "Broadcast phone beacon (laptop can find this phone)"
            setOnCheckedChangeListener { _, on -> toggleBeacon(on) }
        }
        scanBtn = Button(this).apply {
            text = "Find my laptop"
            setOnClickListener { toggleScan() }
        }
        val calBtn = Button(this).apply {
            text = "Calibrate (scan with phone 1 m from laptop)"
            setOnClickListener { calibrate() }
        }
        info = TextView(this).apply {
            textSize = 28f
            gravity = Gravity.CENTER
            text = "Idle"
            setPadding(0, pad, 0, pad)
        }
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }

        listOf(beacon, scanBtn, calBtn, info, bar).forEach { root.addView(it) }
        setContentView(root)
        requestNeededPermissions()
        tick()
    }

    private fun requestNeededPermissions() {
        val p = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31) {
            p += Manifest.permission.BLUETOOTH_SCAN
            p += Manifest.permission.BLUETOOTH_ADVERTISE
        } else {
            p += Manifest.permission.ACCESS_FINE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= 33) p += Manifest.permission.POST_NOTIFICATIONS
        val missing = p.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) ActivityCompat.requestPermissions(this, missing.toTypedArray(), 1)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun toggleBeacon(on: Boolean) {
        val i = Intent(this, BeaconService::class.java)
        try {
            if (on) ContextCompat.startForegroundService(this, i) else stopService(i)
        } catch (e: SecurityException) {
            toast("Grant Bluetooth permissions first, then toggle again")
        }
    }

    private fun scanner() = getSystemService(BluetoothManager::class.java)
        ?.adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner

    @SuppressLint("MissingPermission")
    private fun toggleScan() {
        val s = scanner()
        if (s == null) { toast("Turn Bluetooth on"); return }
        try {
            if (scanning) {
                s.stopScan(scanCb)
                scanning = false
                scanBtn.text = "Find my laptop"
                info.text = "Idle"
            } else {
                val filter = ScanFilter.Builder().setManufacturerData(COMPANY_ID, LAPTOP_TAG).build()
                val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
                rssis.clear()
                s.startScan(listOf(filter), settings, scanCb)
                scanning = true
                scanBtn.text = "Stop"
            }
        } catch (e: SecurityException) {
            toast("Grant Bluetooth permissions first")
        }
    }

    private fun calibrate() {
        if (rssis.isEmpty()) { toast("Start scanning first and wait for a reading"); return }
        txAt1m = rssis.average().toInt()
        getPreferences(MODE_PRIVATE).edit().putInt("tx", txAt1m).apply()
        toast("Calibrated: $txAt1m dBm at 1 m")
    }

    private fun tick() {
        var delay = 500L
        if (scanning) {
            if (rssis.isNotEmpty() && SystemClock.elapsedRealtime() - lastSeen < 5000) {
                val avg = rssis.average()
                val dist = 10.0.pow((txAt1m - avg) / (10 * pathLoss))
                val label = when {
                    avg > -55 -> "VERY CLOSE"
                    avg > -70 -> "Warm"
                    avg > -85 -> "Cold"
                    else -> "Far"
                }
                info.text = "%s\n%.0f dBm ~ %.1f m".format(label, avg, dist)
                bar.progress = ((avg + 100) * 2).toInt().coerceIn(0, 100)
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
                delay = (dist * 200).toLong().coerceIn(200L, 2000L)
            } else {
                rssis.clear()
                info.text = "Searching..."
                bar.progress = 0
            }
        }
        handler.postDelayed({ tick() }, delay)
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (scanning) try { scanner()?.stopScan(scanCb) } catch (e: SecurityException) {}
        tone.release()
        super.onDestroy()
    }
}
