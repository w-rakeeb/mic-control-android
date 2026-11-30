Mic Control App for Android
Version 1.0.0

A local build writes the signed Mic Control APK to the release folder. The
source and PowerShell build script are in this project. The app is independent of
Running Services and uses its charcoal, slate and pale blue palette.

Quick mute
  Uses Android's audio mute control. The app reads the system state back
  after each change. Android and the device firmware determine how that
  control applies to individual audio routes and calls.

Microphone access
  Connect Shizuku to control Android's microphone privacy switch from
  the app. This is independent of quick mute. If Shizuku is unavailable,
  Android's own Mic access control is still available in Quick Settings
  on supported devices. A hardware privacy switch has to be changed
  physically. The app does not request access to record audio.

Floating button
  Tap Show button and allow Mic Control to display over other apps.
  Notifications are optional and give you a Hide button action. Drag the
  button to move it. Customize changes the action, label, size, opacity,
  edge snapping and position. The overlay can be hidden from the main
  screen. It is user-started and does not start automatically at reboot.

Build
  Run .\Build.ps1 in PowerShell with the Android SDK and JDK under
  D:\Codex\Shared Build Tools. The build runs microphone privacy parser
  assertions and signs release\Mic Control.apk with the local key in
  work. Preserve that key for future updates to this install. The build
  script accepts -Sdk and -Jdk to override the local tool paths.
