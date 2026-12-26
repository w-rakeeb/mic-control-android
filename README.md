# Mic Control for Android

[![Mic Control for Android on a phone showing Quick mute, floating controls and Hard Lock](docs/images/cover.png)](https://mic-control-android.vercel.app/)

**[Download the signed APK](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/Mic-Control-1.7.2.apk)** · [Explore the website](https://mic-control-android.vercel.app/) · [Release notes](https://github.com/w-rakeeb/mic-control-android/releases/tag/v1.7.2) · [Report an issue](https://github.com/w-rakeeb/mic-control-android/issues)

Mic Control puts a microphone button over your Android apps. Tap it to mute, or hold to speak and release to mute again. Quick mute and push to talk work without Shizuku.

**Android 12+** · **Version 1.7.2** · **834 KiB** · [SHA-256](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/SHA256SUMS.txt)

## Get started

1. Download the APK on your phone. Open it and follow the installation prompt. If Android asks, allow installs from the app that opened the file.
2. Tap **Mute microphone** to try Quick mute. Tap again to unmute.
3. Tap **Show button** and allow display over other apps. Drag the floating button to move it.
4. Open **Customize** to choose **Push to talk** or enable **Hold for floating menu**.

Install later releases over your existing copy to keep your settings. You can install 1.7.2 over the signed 1.0.0 release.

## Inside the app

[![Three phones showing the floating button editor, Touch Lock gestures and theme picker](docs/images/options-art.png)](https://mic-control-android.vercel.app/#screens)

Open the full-resolution OnePlus 15 screenshots for [Microphone](docs/screenshots/home.png), [Floating button](docs/screenshots/custom.png), [Settings](docs/screenshots/settings.png) and [Themes](docs/screenshots/themes.png).

Choose an icon or a labeled button, adjust size and opacity, and set the card color. The ten themes include Instrument Serif, General Sans, Geist, Satoshi, Cal Sans and Inter.

## Controls

[![The five hold-menu actions around the floating mic button, with advanced controls enabled](docs/images/shortcuts.png)](https://mic-control-android.vercel.app/#controls)

Hold the floating button for shortcuts. In Push to talk mode, use the three dots instead. Hard Lock appears when advanced controls are enabled.

| Control | What happens |
| --- | --- |
| **Quick mute** | Changes Android’s audio mute setting. The active service monitors and reapplies a mute you set in the app. |
| **Push to talk** | Hold to speak for up to 30 seconds. Releasing the button mutes again. Android mic access must be allowed. |
| **Mic access** | Open Android privacy settings, or use Shizuku to toggle Android’s microphone privacy switch directly. |
| **Hard Lock** | Uses Shizuku to reapply a microphone privacy block if it changes. Confirm to release the lock. |
| **Touch Lock** | Catches taps and edge swipes. The shield pauses on the lock screen and returns after you unlock your phone. Use the configured hold or three-tap gesture to dismiss it. |
| **Hide floating** | Removes the floating button and leaves your mic settings alone. |
| **Quit app** | Restores the audio mute and microphone access settings saved before the app changed them, then closes the button and service. |

In **Settings**, choose **Keep floating after Recents clear** to keep the service running after you swipe away the task. Android may stop background services. The floating button stays off after a reboot until you enable it again.

**Per-app audio settings** opens Android’s microphone permission and notification controls for a selected app. Separate media volume depends on device support.

## Privacy and permissions

The [app manifest](source/AndroidManifest.xml) requests neither audio recording nor internet access. The app uses Android’s audio settings and a foreground service. Enable optional permissions only for features you use.

- **Display over other apps** lets the floating button appear over calls and other apps.
- **Accessibility** is optional for Touch Lock. Enable **Mic Control Touch Lock** in Android Accessibility, choose the unlock gesture in Settings, then select **Lock touches**. The [service configuration](source/res/xml/touch_lock_accessibility.xml) disables window content retrieval.
- **Shizuku** enables advanced mic access and Hard Lock. [Set up Shizuku](https://shizuku.rikka.app/guide/setup/), turn on **Advanced controls with Shizuku** in Settings and authorize Mic Control.

Call apps, Bluetooth devices and Android versions may handle audio differently. Hard Lock depends on a running service and Shizuku. Android controls emergency-call access. Test your own call setup before relying on mute. [Android microphone privacy controls](https://developer.android.com/training/permissions/explaining-access#toggles)

## Build and verify

On Windows, use JDK 21, Android SDK Platform 36 and Build-Tools 36.0.0. From the repository root, run PowerShell with the paths to your SDK and JDK.

```powershell
.\Build.ps1 -Sdk 'C:\Android\Sdk' -Jdk 'C:\Java\jdk-21'
```

The script checks the privacy parser, Hard Lock and radial layout, then signs and verifies `release\Mic Control.apk`. It creates a local signing key under `work` on first use. Keep your key private. A locally signed build cannot update an APK signed by another key.

To verify the downloaded release, compare the output below with [SHA256SUMS.txt](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/SHA256SUMS.txt).

```powershell
Get-FileHash .\Mic-Control-1.7.2.apk -Algorithm SHA256
```

### Website and artwork

The static site lives in [docs](docs) and deploys to Vercel. Its relative URLs also support GitHub Pages. The signed APK stays under GitHub Releases. To regenerate the artwork from the four Android screenshots and test the site with Chrome, run the following from the repository root. Set `CHROME_PATH` if Chrome is installed outside the default Windows location.

```powershell
npm --prefix web ci
npm --prefix web run art
npm --prefix web test
```

### Credits

- [Shizuku API and third-party notices](THIRD_PARTY_NOTICES.txt)
- [Bencho Liquid Toggle](https://bencho.dev/blocks/liq-toggle) inspired the native floating control. The Accessibility overlay follows the approach demonstrated by [Nightly Nexus Touch Blocker](https://github.com/NightlyNexus/TouchBlocker).
- The APK includes licenses for the theme fonts. The build fetches General Sans and Satoshi from [Fontshare](https://www.fontshare.com/licenses/itf-ffl) and keeps the standalone files in the ignored cache. The website uses [Geist](docs/assets/Geist-OFL.txt).
