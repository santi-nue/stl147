see noservice branch for one easy version without service

# SimpleWebDav

A minimal Android WebDAV server built with Kotlin and NanoHTTPD. It serves files from the app's private `noBackupFilesDir`, supports browser-based directory listings, and allows uploads and downloads over a local Wi-Fi network.

## Features

- WebDAV server running directly on Android
- Serves files from `noBackupFilesDir/webdav`
- Supports `OPTIONS`, `GET`, `HEAD`, `PUT`, `DELETE`, `MKCOL`, and `PROPFIND`
- HTML directory listing when opened in a web browser
- File uploads through HTTP `PUT`
- In-app file browser with folder navigation
- No root access required
- No external storage permission required
- Files are excluded from Android Auto Backup

## Requirements

- Android 7.0 (API 24) or newer
- Android Studio
- Gradle 8.9
- Android Gradle Plugin 8.7.2
- Kotlin 1.9.24
- NanoHTTPD 2.3.1

## Project structure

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

## Build

Clone the repository and open it in Android Studio.

From the project root, build a debug APK:

```bash
./gradlew assembleDebug
```

The APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install it on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Usage

1. Launch the app on your Android device.
2. Connect the phone and your computer to the same Wi-Fi network.
3. Find the phone's local IP address in Android Wi-Fi settings.
4. Open the WebDAV URL in a browser or WebDAV client:

```text
http://<PHONE-IP>:8080/
```

Example:

```text
http://192.168.1.50:8080/
```

The app displays the storage folder and the server URL on launch.

## Storage location

Files are stored in:

```text
/data/user/0/<package-name>/no_backup/webdav/
```

The actual package path may resolve differently depending on the Android version. The app canonicalizes the root internally to avoid path mismatches.

Files in `noBackupFilesDir` are:

- Private to the app
- Excluded from Android Auto Backup
- Removed when the app is uninstalled

## WebDAV methods

| Method | Purpose |
|---|---|
| `OPTIONS` | Advertises WebDAV support |
| `GET` | Downloads a file or shows an HTML directory listing |
| `HEAD` | Returns file metadata without the body |
| `PUT` | Uploads or replaces a file |
| `DELETE` | Deletes a file or folder |
| `MKCOL` | Creates a folder |
| `PROPFIND` | Lists files and folders as WebDAV XML |

## Uploading files

Using curl:

```bash
curl -T myfile.txt http://192.168.1.50:8080/myfile.txt
```

Create a folder and upload into it:

```bash
curl -X MKCOL http://192.168.1.50:8080/photos/
curl -T photo.jpg http://192.168.1.50:8080/photos/photo.jpg
```

Download a file:

```bash
curl -O http://192.168.1.50:8080/myfile.txt
```

Delete a file:

```bash
curl -X DELETE http://192.168.1.50:8080/myfile.txt
```

## Testing with curl

Check WebDAV support:

```bash
curl -i -X OPTIONS http://192.168.1.50:8080/
```

List the root folder:

```bash
curl -X PROPFIND -H "Depth: 1" http://192.168.1.50:8080/
```

A correct response uses HTTP `207 Multi-Status` and returns XML with a `<D:multistatus>` element.

## Windows network drive

Windows 10 and 11 restrict Basic authentication over HTTP by default. To allow it, open Command Prompt as Administrator and run:

```cmd
reg add "HKLM\SYSTEM\CurrentControlSet\Services\WebClient\Parameters" /v BasicAuthLevel /t REG_DWORD /d 2 /f
```

Restart the WebClient service:

```cmd
net stop webclient
net start webclient
```

Map the drive from File Explorer:

1. Right-click **This PC**.
2. Choose **Map network drive**.
3. Select a drive letter.
4. Enter the server URL:

```text
http://192.168.1.50:8080/
```

5. Check **Connect using different credentials**.
6. Enter any username and password. The server does not validate credentials.

Alternatively, use Command Prompt:

```cmd
net use Z: http://192.168.1.50:8080/ /user:any anything /persistent:no
```

Windows WebClient limits uploads to about 50 MB by default. To raise the limit, adjust `FileSizeLimitInBytes` under the same registry key and restart the WebClient service.

## Security

This project is intended for trusted local networks only.

- There is no authentication.
- There is no HTTPS or TLS encryption.
- Do not expose the server directly to the internet.
- Do not use it on public Wi-Fi.
- Use a VPN if you need remote access.

For production use, add authentication, HTTPS, and proper access controls.

## Limitations

- No `LOCK` or `UNLOCK` support
- No `MOVE` or `COPY` support
- No authentication
- No HTTPS
- The server runs only while the app is open
- Some WebDAV clients may fail when renaming or moving files
- Windows Explorer may behave differently from dedicated WebDAV clients

## Troubleshooting

### Browser shows only the word "Directory"

The browser is making a `GET` request to a folder. The server should return an HTML directory listing instead of a plain text response.

### WebDAV client returns a parsing error for "Multi-Status"

Use NanoHTTPD's built-in status:

```kotlin
Response.Status.MULTI_STATUS
```

Do not create a custom `IStatus` object for `207`.

### Upload fails with EOFException

Use `session.parseBody()` for `PUT` requests instead of reading and closing `session.inputStream` directly.

### Delete does not work in Windows

Return `200 OK` with `Content-Length: 0` for successful deletes. Some Windows WebDAV clients handle this better than `204 No Content`.

### WebDAV client shows `no_backup` in file names

The `PROPFIND` href is using an absolute path instead of a path relative to the server root. Canonicalize the root once and build hrefs from the canonical root path.

### Browser shows no response

Check Logcat for:

- `BindException: Address already in use`
- `SecurityException`
- `IOException`

Force-stop the app and launch it again if port `8080` is already in use.

### Windows cannot connect

Confirm that:

- The phone and PC are on the same Wi-Fi network.
- The app is open and the server is running.
- `BasicAuthLevel` is set to `2`.
- The WebClient service has been restarted.
- Windows Firewall or router client isolation is not blocking the connection.

## Acknowledgements

Built with [NanoHTTPD](https://github.com/NanoHttpd/nanohttpd), a lightweight embeddable HTTP server for Java and Android.

## License

MIT License. Replace this section with your preferred license if needed.
