package com.example.simplewebdav

import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone

class WebDavServer(
    port: Int,
    private val root: File
) : NanoHTTPD(port) {


private val rootDir: File = try {
    root.canonicalFile
} catch (e: Exception) {
    root.absoluteFile
}

    
    override fun serve(session: IHTTPSession): Response {
        val rawPath = URLDecoder.decode(session.uri, "UTF-8").trimStart('/')
        val target = File(root, rawPath).canonicalFile


val target = File(rootDir, rawPath).canonicalFile

if (!isInsideRoot(target)) {
    return text(Response.Status.FORBIDDEN, "Forbidden")
}
        
        return try {
            when (session.method) {
                Method.OPTIONS -> options()
                Method.GET, Method.HEAD -> get(target, session.method == Method.HEAD)
                Method.PUT -> put(session, target)
                Method.DELETE -> delete(target)
                Method.MKCOL -> mkcol(target)
                Method.PROPFIND -> propfind(target, session)
                else -> text(Response.Status.METHOD_NOT_ALLOWED, "Not supported")
            }
        } catch (e: Exception) {
            text(Response.Status.INTERNAL_ERROR, e.message ?: "Internal error")
        }
    }

    private fun options(): Response {
        val response = newFixedLengthResponse(Response.Status.OK, "text/plain", "")
        response.addHeader("DAV", "1, 2")
        response.addHeader(
            "Allow",
            "OPTIONS, GET, HEAD, PUT, DELETE, MKCOL, PROPFIND"
        )
        return response
    }

    private fun get(file: File, headOnly: Boolean): Response {
        if (!file.exists()) {
            return text(Response.Status.NOT_FOUND, "Not found")
        }

        if (file.isDirectory) {
            if (headOnly) {
                return newFixedLengthResponse(
                    Response.Status.OK,
                    "text/html; charset=utf-8",
                    ""
                )
            }
            return directoryListing(file)
        }

        val length = file.length()
        val stream = if (headOnly) null else file.inputStream()

        return newFixedLengthResponse(
            Response.Status.OK,
            "application/octet-stream",
            stream,
            length
        )
    }

    /**
     * Handles WebDAV uploads via HTTP PUT.
     *
     * Example:
     * curl -T photo.jpg http://192.168.1.50:8080/photos/photo.jpg
     *
     * Writes to a temporary file first, then renames it, so clients
     * never see a half-written upload.
     */
    


private fun put(session: IHTTPSession, file: File): Response {
    file.parentFile?.mkdirs()

    val tempFile = File(file.parentFile, ".${file.name}.uploading")

    try {
        // Let NanoHTTPD consume the request body safely
        val body = HashMap<String, String>()
        session.parseBody(body)

        val uploadedPath = body["content"]
            ?: return text(
                Response.Status.BAD_REQUEST,
                "Missing upload body"
            )

        val uploadedFile = File(uploadedPath)

        if (!uploadedFile.exists()) {
            return text(
                Response.Status.INTERNAL_ERROR,
                "Uploaded body not found"
            )
        }

        uploadedFile.copyTo(tempFile, overwrite = true)
        uploadedFile.delete()

        if (file.exists()) {
            file.delete()
        }

        val moved = tempFile.renameTo(file)
        if (!moved) {
            tempFile.copyTo(file, overwrite = true)
            tempFile.delete()
        }

        return text(Response.Status.CREATED, "Created")
    } catch (e: Exception) {
        tempFile.delete()
        return text(
            Response.Status.INTERNAL_ERROR,
            "Upload failed: ${e.message}"
        )
    }
}


private fun delete(file: File): Response {
    if (!file.exists()) {
        // Deleting something already gone is still a success for WebDAV
        val response = newFixedLengthResponse(
            Response.Status.NO_CONTENT,
            "text/plain",
            ""
        )
        response.addHeader("Content-Length", "0")
        return response
    }

    val deleted = if (file.isDirectory) {
        file.deleteRecursively()
    } else {
        file.delete()
    }

    return if (deleted) {
        // Windows WebDAV handles 200 better than 204 here
        val response = newFixedLengthResponse(
            Response.Status.OK,
            "text/plain",
            ""
        )
        response.addHeader("Content-Length", "0")
        response
    } else {
        text(Response.Status.INTERNAL_ERROR, "Delete failed")
    }
}
    

    private fun mkcol(file: File): Response {
        return if (file.mkdirs()) {
            text(Response.Status.CREATED, "Created")
        } else {
            text(Response.Status.CONFLICT, "Already exists")
        }
    }
    


    

private fun propfind(file: File, session: IHTTPSession): Response {
    if (!file.exists()) {
        return text(Response.Status.NOT_FOUND, "Not found")
    }

    val depth = session.headers["depth"] ?: "1"
    val entries = mutableListOf(file)

    if (file.isDirectory && depth != "0") {
        file.listFiles()?.let { entries.addAll(it) }
    }

    // val rootPath = root.canonicalPath
    val rootPath = rootDir.path

    
    val xml = buildString {
        append("""<?xml version="1.0" encoding="utf-8"?>""")
        append("""<D:multistatus xmlns:D="DAV:">""")

        for (entry in entries) {
            val entryPath = entry.canonicalPath

            val relative = entryPath
                .removePrefix(rootPath)
                .trimStart(File.separatorChar)
                .replace(File.separatorChar, '/')

            val href = if (relative.isEmpty()) {
                "/"
            } else {
                "/$relative" + if (entry.isDirectory) "/" else ""
            }

            append("<D:response>")
            append("<D:href>").append(escapeXml(href)).append("</D:href>")
            append("<D:propstat><D:prop>")

            append("<D:displayname>")
                .append(escapeXml(entry.name.ifEmpty { "/" }))
                .append("</D:displayname>")

            if (entry.isDirectory) {
                append("<D:resourcetype><D:collection/></D:resourcetype>")
            } else {
                append("<D:resourcetype/>")
                append("<D:getcontentlength>")
                    .append(entry.length())
                    .append("</D:getcontentlength>")
            }

            append("<D:getlastmodified>")
                .append(httpDate(entry.lastModified()))
                .append("</D:getlastmodified>")

            append("</D:prop>")
            append("<D:status>HTTP/1.1 200 OK</D:status>")
            append("</D:propstat>")
            append("</D:response>")
        }

        append("</D:multistatus>")
    }

    val response = newFixedLengthResponse(
        Response.Status.MULTI_STATUS,
        "application/xml; charset=utf-8",
        xml
    )
    response.addHeader("DAV", "1, 2")
    return response
}




    
    private fun directoryListing(dir: File): Response {
        val files = dir.listFiles()
            ?.sortedWith(
                compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })
            )
            ?: emptyList()

        val html = buildString {
            append("<!doctype html>")
            append("<html><head><meta charset=\"utf-8\">")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
            append("<title>Index of /${escapeHtml(dir.name)}</title>")
            append("<style>")
            append("body{font-family:sans-serif;margin:2rem;}")
            append("li{margin:8px 0;}")
            append("small{color:#666;}")
            append("</style></head><body>")
            append("<h2>Index of /${escapeHtml(dir.name)}</h2>")
            append("<ul>")

            for (file in files) {
                val displayName = if (file.isDirectory) "${file.name}/" else file.name

                val encodedName = java.net.URLEncoder
                    .encode(file.name, "UTF-8")
                    .replace("+", "%20")

                val href = encodedName + if (file.isDirectory) "/" else ""

                append("<li>")
                append("<a href=\"").append(href).append("\">")
                append(escapeHtml(displayName))
                append("</a>")

                if (file.isFile) {
                    append(" <small>(")
                    append(formatSize(file.length()))
                    append(")</small>")
                }

                append("</li>")
            }

            append("</ul>")
            append("</body></html>")
        }

        return newFixedLengthResponse(
            Response.Status.OK,
            "text/html; charset=utf-8",
            html
        )
    }

    private fun text(status: Response.Status, message: String): Response {
        return newFixedLengthResponse(status, "text/plain", message)
    }

    private fun escapeXml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun escapeHtml(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(java.util.Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(java.util.Locale.US, "%.1f GB", gb)
    }

    private fun httpDate(millis: Long): String {
        val format = SimpleDateFormat(
            "EEE, dd MMM yyyy HH:mm:ss z",
            java.util.Locale.US
        )
        format.timeZone = TimeZone.getTimeZone("GMT")
        return format.format(Date(millis))
    }


private fun isInsideRoot(file: File): Boolean {
    val rootPath = rootDir.path
    return file.path == rootPath ||
        file.path.startsWith(rootPath + File.separator)
}


    
}
