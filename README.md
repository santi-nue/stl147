# Kotlin Android Scaffold Template

A GitHub Actions template that generates a minimal Kotlin Android app, commits the generated files to your repository, and builds a debug APK.

The template is intended for empty or demo repositories. It overwrites the generated Android project files each time it runs.

## What This Template Does

When you run the workflow, it:

1. Prompts for an app name and an optional package name.
2. Generates a minimal Kotlin Android project.
3. Generates the Gradle wrapper.
4. Commits the generated files back to the repository.
5. Builds a debug APK with Gradle.
6. Uploads the APK as a workflow artifact.

## Requirements

- A repository created from this template.
- GitHub Actions enabled for the repository.
- Permission to run workflows and push to the selected branch.
- The default branch must allow pushes from GitHub Actions, or branch protection must be configured to allow the workflow to bypass it.

## How to Use This Template

### 1. Create a repository from the template

On the template repository page:

1. Click **Use this template**.
2. Select **Create a new repository**.
3. Choose an owner, repository name, and visibility.
4. Click **Create repository**.

### 2. Open the workflow

In your new repository:

1. Open the **Actions** tab.
2. Select **Scaffold and Build Kotlin Android App**.
3. Click **Run workflow**.

### 3. Enter the app details

The workflow form asks for:

| Input | Required | Default | Description |
|---|---|---|---|
| `app_name` | Yes | `ScaffoldApp` | The name used for the generated Android project and launcher label. |
| `package_name` | No | Derived | The Android package name and application ID, for example `com.mycompany.myapp`. |

If `package_name` is left blank, the workflow derives one from the app name:

```text
com.example.<lowercase-app-name>
```

For example, an app name of `My Notes` produces:

```text
com.example.mynotes
```

### 4. Run the workflow

Click **Run workflow** to start the scaffold and build jobs.

The `scaffold` job creates and commits the Android project. The `build` job then checks out the latest branch and runs:

```bash
./gradlew assembleDebug
```

### 5. Download the APK

After the workflow finishes:

1. Open the completed workflow run.
2. Scroll to the **Artifacts** section.
3. Download `app-debug-apk`.
4. Extract the archive to get `app-debug.apk`.

## Generated Project Files

The workflow creates or updates these files:

```text
.
├── .github/
│   ├── actions/
│   │   └── scaffold-android/
│   │       └── action.yml
│   └── workflows/
│       └── android-scaffold-build.yml
├── app/
│   ├── build.gradle.kts
│   └── src/
│       └── main/
│           ├── AndroidManifest.xml
│           └── java/
│               └── <package path>/
│                   └── MainActivity.kt
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   └── wrapper/
├── gradlew
└── gradlew.bat
```

## App Name Handling

The app name is sanitized before it is used in the Android project:

- Spaces and special characters are removed.
- The result is used for the Gradle root project name.
- The result is used for the Android launcher label.
- If the sanitized name starts with a number, the derived package segment is prefixed with `app`.

For example:

| App name | Project name | Derived package |
|---|---|---|
| `My Notes` | `MyNotes` | `com.example.mynotes` |
| `Demo App` | `DemoApp` | `com.example.demoapp` |
| `123 App` | `123App` | `com.example.app123app` |

## Package Name Handling

If you provide `package_name`, it is normalized as follows:

- Converted to lowercase.
- Characters other than letters, numbers, and dots are removed.
- Repeated dots are collapsed.
- Leading and trailing dots are removed.

Use a valid Java-style package name you control, such as:

```text
com.yourcompany.yourapp
```

The package name becomes both the Android `namespace` and `applicationId`, so choose it carefully before publishing the app.

## Workflow Permissions

The workflow declares:

```yaml
permissions:
  contents: write
```

This allows the workflow to commit the generated project files and push them back to the repository.

## Branch Protection

If the target branch is protected, the push from `GITHUB_TOKEN` may be rejected. To fix this, either:

- Allow GitHub Actions to bypass the branch protection rule.
- Run the workflow on an unprotected branch.
- Change the workflow to open a pull request instead of pushing directly.

## Customizing the Template

The Android and Kotlin versions are defined in:

```text
.github/actions/scaffold-android/action.yml
```

Look for:

```kotlin
id("com.android.application") version "8.7.3"
id("org.jetbrains.kotlin.android") version "2.0.21"
```

The Gradle version is set in the same action:

```yaml
with:
  gradle-version: '8.9'
```

Update these versions together and verify that the Android Gradle Plugin, Kotlin plugin, Gradle, and compile SDK versions are compatible.

## Troubleshooting

### The workflow does not appear in the Actions tab

Make sure the workflow file exists at:

```text
.github/workflows/android-scaffold-build.yml
```

Also confirm that Actions are enabled under **Settings > Actions > General**.

### The scaffold job fails while pushing

Check branch protection rules and confirm the workflow has:

```yaml
permissions:
  contents: write
```

### The build job cannot find the generated files

The build job checks out the latest branch after the scaffold job commits. Confirm that the scaffold commit succeeded and that the build job uses:

```yaml
with:
  ref: ${{ github.ref_name }}
```

### The APK artifact is missing

Confirm that the Gradle build completed successfully and that this file exists:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Notes

- This template generates a minimal app without AndroidX or Compose dependencies.
- The generated app uses a plain `Activity` and a `TextView`.
- Re-running the workflow updates the generated project files.
- The workflow does not create a signed release APK.
