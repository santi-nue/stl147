package com.example.simplewebdav

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = File(noBackupFilesDir, "webdav").apply { mkdirs() }

        // Start the WebDAV foreground service
        val serviceIntent = Intent(this, WebDavService::class.java).apply {
            action = WebDavService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        val text = TextView(this).apply {
            textSize = 18f
            setPadding(48, 48, 48, 48)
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

        setContentView(text)
    }
}
