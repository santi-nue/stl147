package com.example.simplewebdav

import android.app.Activity
import android.content.Intent
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {

    private companion object {
        const val NOTIFICATION_PERMISSION_REQUEST = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = File(noBackupFilesDir, "webdav").apply { mkdirs() }

        val statusText = TextView(this).apply {
            textSize = 18f
            setPadding(48, 48, 48, 24)
            text = """
                WebDAV server service

                Storage:
                ${root.absolutePath}

                Connect from another device on the same Wi-Fi:
                http://<PHONE-IP>:8080/

                Upload with:
                curl -T file.txt http://<PHONE-IP>:8080/file.txt
            """.trimIndent()
        }

        val startButton = Button(this).apply {
            text = "Start server"
            setOnClickListener {
                requestNotificationPermissionAndStart()
            }
        }

        val stopButton = Button(this).apply {
            text = "Stop server"
            setOnClickListener {
                stopService(Intent(this@MainActivity, WebDavService::class.java))
            }
        }

        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(48, 48, 48, 48)
                addView(statusText)
                addView(startButton)
                addView(stopButton)
            }
        )

        requestNotificationPermissionAndStart()
    }

    private fun requestNotificationPermissionAndStart() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_PERMISSION_REQUEST
            )
        } else {
            startServerService()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            startServerService()
        }
    }

    private fun startServerService() {
        val intent = Intent(this, WebDavService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }
}
