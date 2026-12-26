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
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/Mic-Control-1.7.2.apk"><img alt="APK size 834 KiB" src="https://img.shields.io/static/v1?label=APK&amp;message=834%20KiB"></a>
</p>
<p align="center">
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/Mic-Control-1.7.2.apk"><strong>Download&nbsp;APK</strong></a> ·
  <a href="https://mic-control-android.vercel.app/#controls">Live&nbsp;tour</a> ·
  <a href="https://github.com/w-rakeeb/mic-control-android/releases/tag/v1.7.2">Release&nbsp;notes</a>
</p>
<p align="center">
  <a href="guides/controls.md">User guide</a> ·
  <a href="PRIVACY.md">Privacy</a> ·
  <a href="guides/build.md">Build&nbsp;the&nbsp;app</a> ·
  <a href="https://github.com/w-rakeeb/mic-control-android/discussions">Discussions</a> ·
  <a href="SUPPORT.md">Support</a>
</p>

[![Mic Control on two Android phones showing Quick mute and the floating button editor](showcase/mic-control.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/showcase/mic-control.png)

## Get started

1. [Download the signed APK](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.7.2/Mic-Control-1.7.2.apk) and open it on Android 12 or later. If prompted, allow installation from the app that opened the file.
2. Tap **Show button** and allow Mic Control to display over other apps. Drag the mic to a comfortable spot.
3. Start a test call. Tap the floating mic to mute, then tap again to unmute. For **Push to talk**, open **Customize → Button action** and select it instead.

Quick mute and push to talk work without Shizuku. The app requests neither audio recording nor internet access. [Check the permissions](PRIVACY.md) · [Verify the APK](SECURITY.md#verify-a-download)

## Choose how you mute

| When you want to… | Choose | How it works |
| --- | --- | --- |
| Step away from a call | **Quick mute** | Tap once to mute Android audio input and again to unmute. |
| Speak only while holding the mic | **Push to talk** | Release to mute. A hold ends after 30 seconds. |
| Block microphone access across apps | **Mic access** | Open Android privacy settings or use Shizuku for a direct toggle. |
| Reapply a privacy block if it changes | **Hard Lock** | The service checks the privacy switch while Shizuku is connected. Confirm to release the lock. |

> [!NOTE]
> Call apps and Bluetooth headsets can change the audio route. Test your setup before relying on mute. Android controls emergency-call access.

## Keep the controls within reach

[![The floating microphone and five labeled shortcuts available with advanced controls](docs/images/shortcuts.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/docs/images/shortcuts.png)

Turn on **Customize → Hold for floating menu**. In Push to talk mode, use the three dots to open the same menu.

- **Touch Lock** catches accidental taps and swipes. Choose a hold or three taps to release it. The shield pauses on the lock screen and resumes after you unlock the phone.
- **Hide floating** removes the button while keeping your current mic settings.
- **Quit app** restores your previous mic settings and closes the service.

[Set up Touch Lock](guides/controls.md#touch-lock) · [Connect Shizuku](guides/controls.md#advanced-controls) · [Troubleshoot a call](SUPPORT.md)

## Make it yours

[![Floating button options, Touch Lock settings and the theme picker on three Android devices](docs/images/options-art.png)](https://raw.githubusercontent.com/w-rakeeb/mic-control-android/main/docs/images/options-art.png)

Choose between two mic icons, add a label, and adjust the button size, opacity and color. Pick from ten app themes, including six with their own typefaces.

<p align="center">
  <a href="https://mic-control-android.vercel.app/screenshots/home.png">Microphone</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/custom.png">Floating button</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/settings.png">Settings</a> ·
  <a href="https://mic-control-android.vercel.app/screenshots/themes.png">Themes</a>
</p>

## Project and community

[Ask a question](https://github.com/w-rakeeb/mic-control-android/discussions/categories/q-a) · [Suggest a feature](https://github.com/w-rakeeb/mic-control-android/discussions/categories/ideas) · [Report a bug](https://github.com/w-rakeeb/mic-control-android/issues/new/choose) · [Report a security concern privately](SECURITY.md)

The Android app lives in [source](source). The [build guide](guides/build.md) covers the Windows toolchain, tests and signing. The [product website](https://mic-control-android.vercel.app/) is built from [docs](docs), with artwork and browser checks in [web](web).

[Contributing](CONTRIBUTING.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Credits and third-party licenses](guides/credits.md)
