This is a Kotlin Multiplatform project targeting Android, iOS.

* [/iosApp](./iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/shared](./shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./shared/src/jvmMain/kotlin)
    folder is the appropriate location.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`
- iOS app: open the [/iosApp](./iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)…

### Releases (CI/CD)

Every push to `main` runs [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml):

1. Runs the unit tests and builds a **signed release APK** (version `1.0.<run number + 1>`).
2. Keeps the APK and `version.json` as a run artifact for 30 days.
3. Copies them over SSH to `/srv/vault-downloads` on the VPS, where the web app serves them at
   `https://poweroftheword.bi/vault/downloads/`. Visitors on an Android phone see an
   **Install Android app** card on the sign-in page and in the menu.

Pull requests to `main` only run the tests and a debug build.

#### One-time setup

**1. Create the signing key** (keep the file and passwords safe: every update must be signed
with the same key, or Android refuses to install it over the old app):

```bash
keytool -genkeypair -v -keystore vault-release.jks -alias vault -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 vault-release.jks > vault-release.jks.b64
```

**2. Add these secrets** in GitHub → this repository → Settings → Secrets and variables → Actions:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | contents of `vault-release.jks.b64` |
| `ANDROID_KEYSTORE_PASSWORD` | the keystore password |
| `ANDROID_KEY_ALIAS` | `vault` |
| `ANDROID_KEY_PASSWORD` | the key password |
| `VPS_HOST`, `VPS_USER`, `VPS_SSH_PORT`, `VPS_SSH_PRIVATE_KEY`, `VPS_KNOWN_HOSTS` | same values as in the web repository |

**3. On the VPS**, let the deploy user write the downloads folder:

```bash
sudo install -d -m 755 -o <VPS_USER> /srv/vault-downloads
```

#### In-app updates

At start-up a release build reads `version.json`. When a newer `versionCode` is published, it
shows **Update available**. **Update** downloads the APK inside the app, checks its SHA-256 and
opens Android's install prompt directly (`PackageInstaller`). The first time, Android asks to
allow installs from Vault. Google Play Protect may also ask to scan the app, because it does not
come from the Play Store. Debug builds from Android Studio never offer updates: their key differs.

#### Installing on a phone

Android never installs an APK from a website silently: that is reserved for app stores and
managed (MDM) devices. The flow is: tap **Install Android app** → open the download → tap
**Install**. The first time, Android asks to allow installs from the browser. A phone that has
a debug build from Android Studio must uninstall it once, because the release key is different.
