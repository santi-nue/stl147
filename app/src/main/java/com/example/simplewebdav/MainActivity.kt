package com.example.simplewebdav

import android.app.Activity
import android.os.Bundle
import android.widget.TextView
import java.io.File

class MainActivity : Activity() {

    private var server: WebDavServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // All served and uploaded files live here:
        // /data/user/0/<package>/no_backup/webdav
        //val root = File(noBackupFilesDir, "webdav").apply { mkdirs() }

        //val root = noBackupFilesDir.apply { mkdirs() }
val root = File(noBackupFilesDir, "webdav")
    .apply { mkdirs() }
    .canonicalFile

        server = WebDavServer(8080, root).also {
             it.start(5000, false)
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

    override fun onDestroy() {
        server?.stop()
        super.onDestroy()
    }
}
