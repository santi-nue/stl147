package com.example.simplewebdav

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestIgnoreBatteryOptimizations()

        val root = File(noBackupFilesDir, "webdav").apply { mkdirs() }

        startWebDavService()

        val statusText = TextView(this).apply {
            textSize = 18f
            setPadding(48, 48, 48, 24)
            text = """
                WebDAV server running

                Storage:
                ${root.absolutePath}

                Connect from another device on the same Wi-Fi:
                http://<PHONE-IP>:8080/

                Upload with:
                curl -T file.txt http://<PHONE-IP>:8080/file.txt
            """.trimIndent()
        }

        val stopButton = Button(this).apply {
            text = "Stop WebDAV server"
            setOnClickListener {
                stopWebDavService()
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(statusText)
            addView(stopButton)
        }

        setContentView(layout)
    }

    private fun startWebDavService() {
        val intent = Intent(this, WebDavService::class.java).apply {
            action = WebDavService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopWebDavService() {
        val intent = Intent(this, WebDavService::class.java).apply {
            action = WebDavService.ACTION_STOP
        }

        // Use startService(), not startForegroundService(), for ACTION_STOP.
        startService(intent)
    }

    private fun requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager

        if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
            return
        }

        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Fallback: open the general battery optimization settings.
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}
