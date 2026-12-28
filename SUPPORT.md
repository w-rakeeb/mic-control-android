# Support

[Ask a question](https://github.com/w-rakeeb/mic-control-android/discussions/categories/q-a) · [Report a bug](https://github.com/w-rakeeb/mic-control-android/issues/new/choose) · [Suggest a feature](https://github.com/w-rakeeb/mic-control-android/discussions/categories/ideas)

## Common problems

| What you see | What to try |
| --- | --- |
| The floating button disappeared | Check **Display over other apps**, then tap **Show button**. Turn on **Keep floating after Recents clear**. After reboot, show the button again. |
| Holding the button starts talking | Push to talk uses the hold gesture. Tap the three dots to open the menu. For Quick mute, enable **Customize → Hold for floating menu**. |
| One tap won’t unmute | Double tap the same control within 1.5 seconds, or change **Settings → Mute protection**. |
| Mute alerts are silent | Check **Settings → Mute protection → Mute alerts** and Android’s notification settings for Mic Control. |
| The tile is missing | In Android Quick Settings, tap **Edit** and look for **Mic mute**. |
| The mic stays silent | Check the call app’s mute button, Android mic access, hardware switches and Hard Lock. Select Quick mute if you were using Push to talk. |
| A call app resets mute | Test the phone and headset separately. Quick mute changes Android audio settings. For a privacy block, see [Hard Lock](guides/controls.md#advanced-controls). |
| Touch Lock stops after unlock | Check that **Mic Control Touch Lock** remains enabled in Android Accessibility. If Android stopped the service, start a new session. |
| Quit cannot restore mic access | Reconnect Shizuku, enable advanced controls and try **Quit app** again. Check Android’s microphone privacy switch. |
| An update will not install | Confirm Android 12 or newer and the [signing certificate](SECURITY.md#verify-a-download). A local build may have a different key. Uninstalling removes your saved settings. |

## Help others reproduce the problem

Include the version from **Settings → About**, phone model, Android version and the steps you took. For audio problems, mention whether you used a headset, a voice chat or a phone call. Redact private details from screenshots. Keep call recordings and pairing codes out of public reports.

[Report a security issue privately](SECURITY.md) · [Full controls guide](guides/controls.md)
