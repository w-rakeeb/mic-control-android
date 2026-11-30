# Mic Control for Android

Mute your microphone from one screen, block microphone access through Android’s privacy control, or keep either action within reach of a floating button.

**[Download the APK](https://github.com/w-rakeeb/mic-control-android/releases/latest)** · Android 12 and newer · [Report an issue](https://github.com/w-rakeeb/mic-control-android/issues)

![Mic Control on Android, showing the microphone controls and the floating button customization dialog](docs/screenshots/showcase.png)

[View microphone controls](docs/screenshots/microphone-controls.png) · [View floating button settings](docs/screenshots/floating-button-settings.png)

## Install

1. Open the [latest release](https://github.com/w-rakeeb/mic-control-android/releases/latest) on your phone and download the APK under **Assets**.
2. Open the downloaded file and follow Android’s installation prompt. If Android asks, allow installs from the app you used to open the APK.
3. Open **Mic Control** and tap **Mute microphone** to use Quick mute. Shizuku is optional for this control.

Install future APKs from the same release page over your existing install to keep your settings.

## Controls

| Control | What it does |
| --- | --- |
| **Quick mute** | Toggles Android’s audio mute setting and reads the state back after each change. Call and Bluetooth audio can behave differently depending on the device. |
| **Block mic access** | Toggles Android’s microphone privacy switch. Start Shizuku and grant Mic Control access when prompted. [Shizuku setup guide](https://shizuku.rikka.app/guide/setup/) |
| **Floating button** | Tap **Show button** and allow display over other apps. Drag to move it. Under **Customize**, pick the action, label, size, opacity, and edge snapping. The optional notification lets you hide it. |

The app requests neither audio recording nor internet access. The floating button starts when you enable it and stays off after a reboot until you turn it on again.

## Build from source

On Windows, install JDK 21, Android SDK Platform 36, and Android SDK Build-Tools 36.0.0. From this repository, run the following in PowerShell with your SDK and JDK paths.

```powershell
.\Build.ps1 -Sdk 'C:\Android\Sdk' -Jdk 'C:\Java\jdk-21'
```

The script checks the microphone privacy parser and writes a signed APK to `release\Mic Control.apk`. Local builds use the signing key in `work` and create one on the first build. Keep that key to update APKs signed by your local build.

[Third-party notices](THIRD_PARTY_NOTICES.txt)
