# Android Release Build

This repository uses a GitHub Actions workflow to build, sign, and publish a release APK for the Kotlin Android app.

The workflow does not scaffold or modify the Android project. It only:

1. Checks out the existing project.
2. Builds the release APK with Gradle.
3. Signs the APK with your release keystore.
4. Uploads the signed APK as a workflow artifact.
5. Creates a GitHub Release when a `v*` tag is pushed.

## Workflow File

The release workflow is located at:

```text
.github/workflows/release.yml
```

It runs in two situations:

- Manually from the GitHub Actions tab.
- Automatically when a tag starting with `v` is pushed, such as `v1.0.0`.

## Prerequisites

Before running the workflow, make sure you have:

- A Kotlin Android project that builds successfully.
- A release keystore.
- The keystore password.
- The key alias.
- The key password.
- Permission to add repository secrets.
- Permission to create GitHub Releases.

## Required Repository Secrets

The workflow expects these four secrets:

| Secret | Purpose |
|---|---|
| `KEYSTORE_BASE64` | The release keystore encoded as a single-line Base64 string |
| `KEYSTORE_PASSWORD` | The password for the keystore |
| `KEY_ALIAS` | The alias of the signing key inside the keystore |
| `KEY_PASSWORD` | The password for the private key |

Add them under:

**Settings > Secrets and variables > Actions > New repository secret**

## Generate a Release Keystore

If you already have a release keystore, skip this section.

Generate a new keystore with `keytool`:

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias release \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

You will be prompted for:

- A keystore password.
- Your name and organization details.
- A key password.

The alias in this example is `release`. You can use a different alias, but the value must match the `KEY_ALIAS` secret.

For PKCS12 keystores, use the same password for the keystore and the key.

## Back Up the Keystore

Store these somewhere safe:

- `release.keystore`
- Keystore password
- Key alias
- Key password

Losing the keystore or its passwords can prevent you from signing updates to an app that is already published.

Do not commit the keystore or its passwords to Git.

Add these entries to `.gitignore`:

```gitignore
*.keystore
*.jks
*.b64
```

## Encode the Keystore as Base64

GitHub Secrets store text, so the binary keystore must be converted to Base64 first.

Run this from the directory containing `release.keystore`:

```bash
base64 < release.keystore | tr -d '\n' > keystore.b64
```

This creates a single-line Base64 string in `keystore.b64`.

### Copy the Base64 value in a Codespace

If you are using GitHub Codespaces, open the file in the editor:

```bash
code keystore.b64
```

Then:

1. Click inside the editor.
2. Press **Ctrl+A** on Windows/Linux or **Cmd+A** on macOS.
3. Press **Ctrl+C** or **Cmd+C**.
4. Paste the value into the `KEYSTORE_BASE64` secret.

The value must be one continuous line with no extra spaces or line breaks.

## Add the Secrets in GitHub

### Using the GitHub web interface

1. Open the repository.
2. Click **Settings**.
3. Open **Secrets and variables**.
4. Click **Actions**.
5. Click **New repository secret**.
6. Add each secret from the table above.

For `KEYSTORE_BASE64`, paste the entire contents of `keystore.b64`.

### Using GitHub CLI

From inside the repository:

```bash
gh secret set KEYSTORE_BASE64 < keystore.b64
gh secret set KEYSTORE_PASSWORD --body 'your-keystore-password'
gh secret set KEY_ALIAS --body 'release'
gh secret set KEY_PASSWORD --body 'your-key-password'
```

To target a different repository:

```bash
gh secret set KEYSTORE_BASE64 \
  --repo owner/repo \
  < keystore.b64
```

Verify the secret names:

```bash
gh secret list
```

GitHub displays the names but never the values.

## Run the Release Workflow Manually

1. Open the repository on GitHub.
2. Click the **Actions** tab.
3. Select **Build Release APK**.
4. Click **Run workflow**.
5. Select the branch.
6. Click **Run workflow** again to start it.

The workflow performs these steps:

1. Sets up JDK 17.
2. Sets up the Android SDK.
3. Sets up Gradle.
4. Decodes the keystore from `KEYSTORE_BASE64`.
5. Runs `./gradlew assembleRelease`.
6. Aligns the APK with `zipalign`.
7. Signs the APK with `apksigner`.
8. Verifies the signature.
9. Uploads the signed APK as an artifact.

## Create a Release with a Tag

To build and publish a GitHub Release automatically:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The workflow runs because the tag matches `v*`.

When the workflow finishes, the signed APK is attached to the GitHub Release for that tag.

## Download the Signed APK

After a successful run:

1. Open the completed workflow run.
2. Scroll to the **Artifacts** section.
3. Download `release-apk`.
4. Extract the archive to get `app-release-signed.apk`.

For tag builds, the APK is also available on the GitHub Releases page.

## How the Signing Works

The workflow creates a temporary keystore file inside the GitHub runner:

```text
$RUNNER_TEMP/release.keystore
```

It then signs the release APK using the Android SDK `apksigner`:

```bash
apksigner sign \
  --ks "$RUNNER_TEMP/release.keystore" \
  --ks-pass "pass:$KEYSTORE_PASSWORD" \
  --key-pass "pass:$KEY_PASSWORD" \
  --ks-key-alias "$KEY_ALIAS" \
  --out "$RUNNER_TEMP/app-release-signed.apk" \
  "$RUNNER_TEMP/app-release-aligned.apk"
```

Finally, it verifies the signed APK:

```bash
apksigner verify "$RUNNER_TEMP/app-release-signed.apk"
```

The keystore is not committed to the repository. It exists only temporarily on the runner.

## Security Notes

- Never commit `release.keystore`, `keystore.b64`, or your passwords.
- Do not paste the Base64 keystore into a workflow log.
- Do not upload the keystore to an untrusted online Base64 service.
- Keep an offline backup of the keystore and passwords.
- Use repository or environment secrets instead of hardcoding values.
- Restrict who can run workflows and change repository secrets.

## Troubleshooting

### `KEYSTORE_BASE64` cannot be decoded

Make sure the secret contains the complete Base64 output as one line.

Regenerate it with:

```bash
base64 < release.keystore | tr -d '\n' > keystore.b64
```

### `apksigner` reports a password error

Check that:

- `KEYSTORE_PASSWORD` matches the keystore password.
- `KEY_PASSWORD` matches the key password.
- `KEY_ALIAS` matches the alias used when the keystore was created.

For PKCS12 keystores, the key password is usually the same as the keystore password.

### No release APK is found

Confirm that the project builds locally with:

```bash
./gradlew assembleRelease
```

The expected output is under:

```text
app/build/outputs/apk/release/
```

### The GitHub Release is not created

The release step only runs for tags starting with `v`.

Push a tag like:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Also confirm the workflow has:

```yaml
permissions:
  contents: write
```

### The workflow cannot push or create a release

Check the repository's Actions permissions under:

**Settings > Actions > General**

Make sure workflows are allowed to read and write repository contents.

## Notes

- This workflow produces a signed release APK.
- It does not produce a signed Android App Bundle (AAB).
- If you need an AAB for Google Play, add a Gradle release signing configuration and run `bundleRelease`.
- The workflow does not publish to Google Play automatically.
