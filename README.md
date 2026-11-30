# Mic Control for Android

Mute your microphone from one screen, block microphone access through Android’s privacy control, or keep either action within reach of a floating button.

**[Download the APK](https://github.com/w-rakeeb/mic-control-android/releases/latest)** · Android 12 and newer · [View the download page](https://w-rakeeb.github.io/mic-control-android/)

[![The Mic Control download page, with the APK link, a phone download QR code, and a OnePlus screenshot](docs/screenshots/download-preview.png)](https://w-rakeeb.github.io/mic-control-android/)

[Microphone controls screenshot](docs/screenshots/microphone-controls.png) · [Floating button settings screenshot](docs/screenshots/floating-button-settings.png) · [Previous showcase](https://github.com/w-rakeeb/mic-control-android/blob/eed118d38a6e9c015fd875f09bc2b75474b43c24/README.md)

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

The theme picker includes Instrument Serif, General Sans, Geist, Satoshi, Cal Sans, and Inter. Each theme uses the original font file and a palette drawn from its reference sheet.

The build fetches General Sans and Satoshi from Fontshare and embeds them for the app interface. The standalone files stay in the ignored build cache. The signed APK includes the license notices for all six fonts. [Fontshare license](https://www.fontshare.com/licenses/itf-ffl)

## Web showcase

GitHub Pages serves the site from `docs/`. After editing `web/showcase.css` or changing Tailwind or daisyUI classes in `docs/index.html`, run `npm --prefix web ci` and `npm --prefix web run build` to regenerate `docs/assets/showcase.css`.

The QR handoff and screenshot selector draw on two 21st.dev references. [App Download Section](https://21st.dev/@ravikatiyar162/components/app-download-section) · [Phone Mockups by Solace UI](https://21st.dev/@solaceui/components/phone-mockups-1)

[Stylesheet licenses](docs/assets/stylesheet-licenses.txt) · [Report an issue](https://github.com/w-rakeeb/mic-control-android/issues)
