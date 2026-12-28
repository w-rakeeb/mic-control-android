# Mic Control privacy and permissions

This document describes the Android app in version 1.8.0. Its [manifest](source/AndroidManifest.xml) requests neither audio recording nor internet access. Mic Control changes Android audio settings. It does not record calls, upload audio or require an account.

## What stays on the device

Mic Control saves appearance preferences, floating button settings and the microphone state it needs to restore when you quit. The [controller](source/java/com/wrakeeb/miccontrol/MicController.java) clears the saved session state after a successful restore. Android app backup is disabled in the manifest.

Audio route protection listens for device and call route changes while mute protection is active. It does not save device names or identifiers. Menu order and protection preferences stay on the phone.

The per-app settings picker queries launchable apps locally. Selecting a result opens Android’s own permission, notification or sound settings.

## Permissions by feature

| Feature | Access | Purpose |
| --- | --- | --- |
| Quick mute and push to talk | Modify audio settings | Read and change Android’s microphone mute state. |
| Quick Settings tile | Android Quick Settings | Let Android display the optional Mic mute tile and send taps to Mic Control. |
| Floating button | Display over other apps | Place the movable mic and its menu over other apps. |
| Background controls | Foreground service and notifications | Keep the button and mute checks running. Warn when mute or Hard Lock is interrupted or unverified. |
| Touch Lock | Optional Accessibility service | Show a shield that intercepts touches. The [service configuration](source/res/xml/touch_lock_accessibility.xml) disables window content retrieval. |
| Mic access and Hard Lock | Optional Shizuku authorization | Read and change microphone privacy for the current Android profile. See the [privacy bridge](source/java/com/wrakeeb/miccontrol/PrivacyShell.java). |

## Turn off optional access

Choose **Quit app** first so Mic Control can restore your previous settings. You can then disable **Mic Control Touch Lock** in Android Accessibility, revoke display over other apps in Android settings and remove the app’s authorization in Shizuku.

## External services

Links to GitHub and the Shizuku guide open outside the app. The product website is hosted on Vercel. Visiting those sites or downloading a release sends normal web requests to the respective host. The Android app’s permission list applies to the app itself.

[Report a privacy concern privately](SECURITY.md) · [User guide](guides/controls.md)
