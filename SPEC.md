# SPEC.md — SimpleWebDav Android WebDAV Server

Version: 1.0  
Status: Implementation specification  
Target: Android application written in Kotlin  
Purpose: Give an LLM or developer a complete, testable specification for building a minimal WebDAV file server on Android.

---

## 1. Project summary

Build an Android app named **SimpleWebDav** that runs a local WebDAV server using NanoHTTPD. The server exposes a private app folder over HTTP on port `8080`, allowing a PC or another device on the same Wi-Fi network to browse, upload, download, create folders, and delete files.

The app must also provide a basic in-app file browser so the user can see the files being served.

The app is intended for trusted local networks only. It does not implement authentication or HTTPS.

---

## 2. Goals

The implementation must:

1. Start a WebDAV server when the app launches.
2. Serve files from `noBackupFilesDir/webdav`.
3. Support the WebDAV methods required for basic file operations.
4. Allow uploads through HTTP `PUT`.
5. Allow downloads through HTTP `GET`.
6. Allow folder creation through `MKCOL`.
7. Allow file and folder deletion through `DELETE`.
8. Allow directory listing through `PROPFIND`.
9. Return an HTML directory listing for browser `GET` requests to folders.
10. Show the server URL and storage path in the app.
11. Show a basic file list in the app.
12. Allow folder navigation in the app.
13. Avoid requiring root access.
14. Avoid requiring external storage permissions.

---

## 3. Non-goals

The implementation must not attempt to provide:

1. User authentication.
2. HTTPS or TLS.
3. Internet exposure.
4. `LOCK` or `UNLOCK` support.
5. `MOVE` or `COPY` support.
6. Background service operation after the app is closed.
7. Multi-user access control.
8. File sharing outside the local network.
9. A production-grade WebDAV server.
10. Integration with Android's Storage Access Framework.

These are explicitly out of scope.

---

## 4. Target environment

| Item | Value |
|---|---|
| Language | Kotlin |
| Minimum Android version | API 24 |
| Compile SDK | 35 |
| Target SDK | 35 |
| Build system | Gradle 8.9 |
| Android Gradle Plugin | 8.7.2 |
| Kotlin plugin | 1.9.24 |
| HTTP server library | NanoHTTPD 2.3.1 |
| Java compatibility | Java 17 |
| UI | Programmatic Android views |

The app must compile with the project structure and Gradle files described in this document.

---

## 5. Architecture

The app has two main components:

1. **MainActivity**
   - Starts the server.
   - Displays the server URL.
   - Displays the storage path.
   - Displays a file list.
   - Handles folder navigation.
   - Stops the server when the activity is destroyed.

2. **WebDavServer**
   - Extends `NanoHTTPD`.
   - Handles HTTP and WebDAV requests.
   - Resolves request paths safely inside the server root.
   - Reads and writes files.
   - Produces WebDAV XML responses.

The server runs on port `8080`.

---

## 6. Required project structure

```text
SimpleWebDav/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── wrapper/
│       └── gradle-wrapper.properties
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/
        └── main/
            ├── AndroidManifest.xml
            └── java/
                └── com/
                    └── example/
                        └── simplewebdav/
                            ├── MainActivity.kt
                            └── WebDavServer.kt
```

No XML layout files are required because the UI is created programmatically.

---

## 7. Storage specification

### 7.1 Root directory

The server root must be:

```kotlin
val root = File(noBackupFilesDir, "webdav").apply { mkdirs() }
```

The app must not call `.canonicalFile` on this value in `MainActivity`.

### 7.2 Canonical root inside the server

`WebDavServer` must canonicalize the root once:

```kotlin
private val rootDir: File = try {
    root.canonicalFile
} catch (e: Exception) {
    root.absoluteFile
}
```

All path checks and relative-path calculations must use `rootDir`.

### 7.3 Storage path on Android

The resolved path is similar to:

```text
/data/user/0/<package-name>/no_backup/webdav/
```

Files in this directory are:

- Private to the app.
- Excluded from Android Auto Backup.
- Deleted when the app is uninstalled.

---

## 8. HTTP and WebDAV API

The server must handle these methods.

| Method | Path | Behavior | Success status |
|---|---|---|---|
| `OPTIONS` | Any | Advertise WebDAV support | `200 OK` |
| `GET` | File | Return file contents | `200 OK` |
| `GET` | Directory | Return HTML directory listing | `200 OK` |
| `HEAD` | File | Return headers without body | `200 OK` |
| `HEAD` | Directory | Return empty headers | `200 OK` |
| `PUT` | File | Upload or replace file | `201 Created` |
| `DELETE` | File | Delete file | `200 OK` |
| `DELETE` | Directory | Delete directory recursively | `200 OK` |
| `MKCOL` | Directory | Create directory | `201 Created` |
| `PROPFIND` | File or directory | Return WebDAV XML listing | `207 Multi-Status` |

Unsupported methods must return `405 Method Not Allowed`.

Requests outside the server root must return `403 Forbidden`.

Missing files must return `404 Not Found`.

---

## 9. Required response headers

### 9.1 OPTIONS response

Must include:

```text
DAV: 1, 2
Allow: OPTIONS, GET, HEAD, PUT, DELETE, MKCOL, PROPFIND
```

### 9.2 PROPFIND response

Must include:

```text
Content-Type: application/xml; charset=utf-8
DAV: 1, 2
```

### 9.3 Directory listing response

Must include:

```text
Content-Type: text/html; charset=utf-8
```

---

## 10. Path resolution and safety

For every request:

1. Decode the URI.
2. Remove the leading slash.
3. Resolve the path against `rootDir`.
4. Canonicalize the resolved file.
5. Verify that the result is inside `rootDir`.

Required helper:

```kotlin
private fun isInsideRoot(file: File): Boolean {
    val rootPath = rootDir.path
    return file.path == rootPath ||
        file.path.startsWith(rootPath + File.separator)
}
```

The root directory itself must be allowed.

Path traversal attempts such as `../../etc/passwd` must be rejected with `403 Forbidden`.

---

## 11. PROPFIND specification

`PROPFIND` must return valid WebDAV XML using the `D:` namespace.

Required behavior:

1. If the target does not exist, return `404 Not Found`.
2. Read the `Depth` header. Default to `1`.
3. If `Depth` is `0`, return only the requested resource.
4. If the target is a directory and `Depth` is not `0`, include its immediate children.
5. Build an `href` for each entry relative to `rootDir`.
6. Include file size for files.
7. Include last-modified date in HTTP date format.
8. Mark directories with `<D:collection/>`.

Required status object:

```kotlin
Response.Status.MULTI_STATUS
```

Do not create a custom `IStatus` object for `207`.

### 11.1 Required XML shape

```xml
<?xml version="1.0" encoding="utf-8"?>
<D:multistatus xmlns:D="DAV:">
  <D:response>
    <D:href>/</D:href>
    <D:propstat>
      <D:prop>
        <D:displayname>webdav</D:displayname>
        <D:resourcetype><D:collection/></D:resourcetype>
        <D:getlastmodified>Thu, 31 Dec 2026 09:00:00 GMT</D:getlastmodified>
      </D:prop>
      <D:status>HTTP/1.1 200 OK</D:status>
    </D:propstat>
  </D:response>
</D:multistatus>
```

### 11.2 Href rules

For the root directory:

```text
/
```

For a file:

```text
/file.txt
```

For a subdirectory:

```text
/photos/
```

For a file inside a subdirectory:

```text
/photos/image.jpg
```

The href must never contain:

```text
/data/
no_backup
com.example.simplewebdav
```

---

## 12. Directory listing specification

A browser `GET` request to a directory must return an HTML page.

The page must include:

1. A heading such as `Index of /`.
2. A list of files and folders.
3. Clickable links for each item.
4. A trailing slash on folder links.
5. File sizes for files.
6. Proper HTML escaping.

Directories must be sorted before files, then alphabetically by name.

File names in links must be URL-encoded. Spaces must become `%20`.

The listing must not expose absolute filesystem paths.

---

## 13. Upload specification

`PUT` must use NanoHTTPD's `parseBody()` method. The server must not read and close `session.inputStream` directly.

Required behavior:

1. Create missing parent directories.
2. Call `session.parseBody(body)`.
3. Read the uploaded body from `body["content"]`.
4. Copy the uploaded body to a temporary file.
5. Replace the destination file if it exists.
6. Rename the temporary file into place.
7. Return `201 Created`.

If the body is missing, return `400 Bad Request`.

If writing fails, return `500 Internal Server Error`.

The upload implementation must avoid exposing partially written files.

---

## 14. Delete specification

`DELETE` must remove a file or directory.

Required behavior:

1. If the target does not exist, return `204 No Content`.
2. If the target is a directory, delete it recursively.
3. If the target is a file, delete it.
4. On success, return `200 OK`.
5. Include `Content-Length: 0`.
6. On failure, return `500 Internal Server Error`.

The `200 OK` response is chosen for Windows WebDAV compatibility.

---

## 15. MKCOL specification

`MKCOL` must create a directory.

Required behavior:

1. Create the directory and any missing parents.
2. Return `201 Created` on success.
3. Return `409 Conflict` if it already exists.

---

## 16. GET and HEAD specification

### 16.1 File GET

Return the raw file contents with:

```text
Content-Type: application/octet-stream
Content-Length: <file size>
```

### 16.2 File HEAD

Return the same headers but no body.

### 16.3 Directory GET

Return the HTML directory listing.

### 16.4 Directory HEAD

Return an empty HTML response.

### 16.5 Missing file

Return `404 Not Found`.

---

## 17. MainActivity specification

`MainActivity` must:

1. Extend `android.app.Activity`.
2. Create the server root.
3. Start `WebDavServer` on port `8080`.
4. Use a read timeout of `5000` milliseconds.
5. Display the server URL.
6. Display the storage path.
7. Display a file list using `ListView` and `ArrayAdapter`.
8. Show directories before files.
9. Show `..` when inside a subfolder.
10. Allow tapping a directory to enter it.
11. Prevent navigation above the server root.
12. Provide a **Refresh** button.
13. Stop the server in `onDestroy()`.

The UI must be created programmatically. No XML layout is required.

---

## 18. AndroidManifest requirements

The manifest must include:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

The main activity must be exported and declared as the launcher activity.

The app must not request external storage permissions.

---

## 19. Build configuration

### 19.1 Root build.gradle.kts

```kotlin
plugins {
    id("com.android.application") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
```

### 19.2 App build.gradle.kts

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.simplewebdav"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.simplewebdav"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
}
```

### 19.3 Gradle wrapper

Use:

```properties
distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
```

---

## 20. Error handling

All request handlers must catch exceptions and return `500 Internal Server Error` with a plain-text message.

The server must not crash the Android app because of a malformed request.

The server must not expose stack traces to the client.

The following conditions must be handled:

- Missing file
- Invalid path
- Path traversal attempt
- Upload failure
- Delete failure
- Directory creation conflict
- Unsupported method
- Malformed PROPFIND request

---

## 21. Security requirements

The implementation must:

1. Reject paths outside the server root.
2. Avoid exposing absolute filesystem paths in HTML.
3. Avoid exposing stack traces.
4. Run only on the local network by default.
5. Document that there is no authentication.
6. Document that there is no HTTPS.
7. Warn users not to expose the server to the internet.

The implementation must not:

1. Add default credentials.
2. Add hidden remote access.
3. Write files outside the app's private storage.
4. Request unnecessary Android permissions.

---

## 22. Acceptance criteria

The implementation is accepted when all of the following are true.

### Build

- The project compiles with Gradle 8.9 and AGP 8.7.2.
- The app installs on an Android 7.0 or newer device.
- The app launches without crashing.

### Server startup

- The app displays `http://<PHONE-IP>:8080/`.
- The browser can open the URL.
- `OPTIONS` returns `DAV: 1, 2`.

### Browser listing

- Opening the root URL shows an HTML file listing.
- Folders appear with a trailing slash.
- File sizes appear next to files.
- Clicking a folder opens it.

### WebDAV listing

- `PROPFIND` returns `207 Multi-Status`.
- The XML contains `<D:multistatus>`.
- The href values are relative to the server root.
- The href values do not contain `/data/` or `no_backup`.

### Upload

- `curl -T file.txt http://PHONE-IP:8080/file.txt` returns `201 Created`.
- The uploaded file appears in the app after refresh.
- The uploaded file can be downloaded with `GET`.
- Windows Explorer can copy a file to the mapped drive without `EOFException`.

### Delete

- `DELETE` returns `200 OK`.
- The file disappears from the server.
- The app list updates after refresh.

### Folder creation

- `MKCOL` creates a folder.
- The folder appears in the browser and WebDAV listing.

### Safety

- A request for `../../etc/passwd` returns `403 Forbidden`.
- A missing file returns `404 Not Found`.
- An unsupported method returns `405 Method Not Allowed`.

---

## 23. Test plan

### 23.1 Browser test

Open:

```text
http://<PHONE-IP>:8080/
```

Expected: HTML directory listing.

### 23.2 OPTIONS test

```bash
curl -i -X OPTIONS http://<PHONE-IP>:8080/
```

Expected:

```text
HTTP/1.1 200 OK
DAV: 1, 2
```

### 23.3 PROPFIND test

```bash
curl -i -X PROPFIND -H "Depth: 1" http://<PHONE-IP>:8080/
```

Expected:

```text
HTTP/1.1 207 Multi-Status
Content-Type: application/xml; charset=utf-8
```

### 23.4 Upload test

```bash
echo "hello" > test.txt
curl -i -T test.txt http://<PHONE-IP>:8080/test.txt
```

Expected: `201 Created`.

### 23.5 Download test

```bash
curl -O http://<PHONE-IP>:8080/test.txt
cat test.txt
```

Expected: `hello`.

### 23.6 Folder test

```bash
curl -i -X MKCOL http://<PHONE-IP>:8080/testfolder/
```

Expected: `201 Created`.

### 23.7 Delete test

```bash
curl -i -X DELETE http://<PHONE-IP>:8080/test.txt
```

Expected: `200 OK` with `Content-Length: 0`.

### 23.8 Windows drive test

1. Set `BasicAuthLevel` to `2`.
2. Restart the WebClient service.
3. Map `http://<PHONE-IP>:8080/` as a network drive.
4. Create a folder.
5. Copy a small file into the drive.
6. Open the file.
7. Delete the file.

Expected: all basic operations succeed.

---

## 24. Known limitations

The implementation does not support:

- `LOCK`
- `UNLOCK`
- `MOVE`
- `COPY`
- `PROPPATCH`
- Authentication
- HTTPS
- Background operation
- Resumable uploads
- Chunked transfer edge cases
- Large file uploads above the Windows WebClient default limit

Some WebDAV clients may fail when renaming or moving files because `MOVE` is not implemented.

---

## 25. LLM implementation instructions

When generating the project, the LLM must:

1. Produce exactly two Kotlin source files: `MainActivity.kt` and `WebDavServer.kt`.
2. Use the package `com.example.simplewebdav`.
3. Use NanoHTTPD 2.3.1.
4. Use Gradle 8.9 and AGP 8.7.2.
5. Use Kotlin 1.9.24.
6. Use `compileSdk = 35`, `minSdk = 24`, and `targetSdk = 35`.
7. Use `noBackupFilesDir/webdav` as the server root.
8. Canonicalize the root inside `WebDavServer`, not in `MainActivity`.
9. Use `Response.Status.MULTI_STATUS` for `PROPFIND`.
10. Use `session.parseBody()` for `PUT`.
11. Return `200 OK` with `Content-Length: 0` for successful `DELETE`.
12. Build `PROPFIND` hrefs relative to the canonical root.
13. Escape XML and HTML output.
14. Avoid importing `java.util.Locale`; use `java.util.Locale.US` fully qualified.
15. Avoid duplicate `target` or `rootDir` declarations.
16. Ensure the project compiles without unresolved references.
17. Include a README with build, usage, security, and troubleshooting instructions.
18. Document that the server is for trusted local networks only.

The final code must be syntactically valid Kotlin and must not include placeholder comments where implementation is required.

---

## 26. Definition of done

The project is complete when:

- It builds successfully.
- The app starts the WebDAV server.
- The browser shows a directory listing.
- A WebDAV client can list files.
- A file can be uploaded.
- A file can be downloaded.
- A file can be deleted.
- A folder can be created.
- Windows can map the server as a network drive.
- No path traversal is possible.
- The README explains setup and limitations.

---

## 27. License

MIT License. Replace with the preferred license before publishing.
