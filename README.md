<p align="center">
  <a href="https://mic-control-android.vercel.app/"><img src="showcase/mic.png" width="96" height="96" alt="Mic Control"></a>
</p>
<h1 align="center">Mic Control</h1>
<p align="center"><strong>Mute your Android microphone without leaving the call.</strong></p>
<p align="center">
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/w-rakeeb/mic-control-android"></a>
  <a href="https://github.com/w-rakeeb/mic-control-android/releases"><img alt="Total release asset downloads" src="https://img.shields.io/github/downloads/w-rakeeb/mic-control-android/total"></a>
  <img alt="Android 12 or later" src="https://img.shields.io/static/v1?label=Android&amp;message=12%2B">
  <a href="guides/controls.md#advanced-controls"><img alt="Shizuku is optional" src="https://img.shields.io/static/v1?label=Shizuku&amp;message=optional"></a>
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/download/v1.8.0/Mic-Control-1.8.0.apk"><img alt="APK size 846 KiB" src="https://img.shields.io/static/v1?label=APK&amp;message=846%20KiB"></a>
</p>
<p align="center">
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/download/v1.8.0/Mic-Control-1.8.0.apk"><strong>Download&nbsp;APK</strong></a> ·
  <a href="https://mic-control-android.vercel.app/#controls">Live&nbsp;tour</a> ·
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/tag/v1.8.0">Release&nbsp;notes</a>
</p>
<p align="center">
  <a href="guides/controls.md">User guide</a> ·
  <a href="PRIVACY.md">Privacy</a> ·
  <a href="guides/build.md">Build&nbsp;the&nbsp;app</a> ·
  <a href="https://github.com/w-rakeeb/mic-control-android/discussions">Discussions</a> ·
  <a href="SUPPORT.md">Support</a>
</p>

[![Mic Control on two Android phones showing Quick mute and Mute protection](showcase/mic-control.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/showcase/mic-control.png)

## What’s new in 1.8.0

**One tap mutes. Two taps unmute.** Tap the same control twice within 1.5 seconds. If you only tap once, the mic stays muted. To switch back to one tap, open **Settings → Mute protection**.

| Feature | Where to find it |
| --- | --- |
| Recheck mute when a headset connects or the call switches devices | Settings → Mute protection → Audio route protection |
| Get a warning when mute or Hard Lock is interrupted or can’t be verified | Settings → Mute protection → Mute alerts |
| Mute from the notification shade | Settings → Quick Settings tile → Add Mic mute |
| Choose which shortcuts appear and change their order | Customize → Menu shortcuts |

[Try the gesture](https://mic-control-android.vercel.app/#protection) · [View the protection screen](https://mic-control-android.vercel.app/screenshots/protection.png) · [See how the controls work](guides/controls.md#mute-protection) · [Verify the APK](SECURITY.md#verify-a-download)

## Get started

1. [Download the signed APK](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.8.0/Mic-Control-1.8.0.apk) and open it on Android 12 or later. If prompted, allow installation from the app that opened the file.
2. Tap **Show button** and allow Mic Control to display over other apps. Drag the mic to a comfortable spot.
3. Start a test call. Tap the floating mic to mute, then double tap to unmute. For **Push to talk**, open **Customize → Button action** and select it instead.

Quick mute and push to talk work without Shizuku. The app requests neither audio recording nor internet access. [Check the permissions](PRIVACY.md)

## Choose how you mute

| When you want to… | Choose | How it works |
| --- | --- | --- |
| Step away from a call | **Quick mute** | Tap once to mute and twice to unmute by default. |
| Speak only while holding the mic | **Push to talk** | Release to mute. A hold ends after 30 seconds. |
| Block microphone access across apps | **Mic access** | Open Android privacy settings or use Shizuku for a direct toggle. |
| Reapply a privacy block if it changes | **Hard Lock** | The service checks the privacy switch while Shizuku is connected. Confirm to release the lock. |

> [!NOTE]
> Call apps and Bluetooth headsets can change the audio route. Test your setup before relying on mute. Android controls emergency-call access.

## Keep the controls within reach

[![The floating microphone and five labeled shortcuts available with advanced controls](docs/images/shortcuts.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/docs/images/shortcuts.png)

Turn on **Customize → Hold for floating menu**. Open **Menu shortcuts** to hide actions or move them with the arrows. Hold the mic to open your menu. In Push to talk mode, use the three dots.

- **Touch Lock** catches accidental taps and swipes. Choose a hold or three taps to release it. The shield pauses on the lock screen and resumes after you unlock the phone.
- **Hide floating** removes the button while keeping your current mic settings.
- **Quit app** restores your previous mic settings and closes the service.

[Set up Touch Lock](guides/controls.md#touch-lock) · [Connect Shizuku](guides/controls.md#advanced-controls) · [Troubleshoot a call](SUPPORT.md)

## Make it yours

[![Mute protection, Quick Settings setup and the theme picker on three Android devices](docs/images/options-art.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/docs/images/options-art.png)

Choose between two mic icons, add a label, and adjust the button size, opacity and color. Pick from ten app themes, including six with their own typefaces.

<p align="center">
  <a href="https://mic-control-android.vercel.app/screenshots/home.png">Microphone</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/protection.png">Mute protection</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/settings.png">Settings</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/themes.png">Themes</a>
</p>

## Project and community

[Ask a question](https://github.com/w-rakeeb/mic-control-android/discussions/categories/q-a) · [Suggest a feature](https://github.com/w-rakeeb/mic-control-android/discussions/categories/ideas) · [Report a bug](https://github.com/w-rakeeb/mic-control-android/issues/new/choose) · [Report a security concern privately](SECURITY.md)

The Android app lives in [source](source). The [build guide](guides/build.md) covers the Windows toolchain, tests and signing. The [product website](https://mic-control-android.vercel.app/) is built from [docs](docs), with artwork and browser checks in [web](web).

[Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Credits and third-party licenses](guides/credits.md)
