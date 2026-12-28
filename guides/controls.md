# Mic Control user guide

[Download for Android 12+](https://github.com/w-rakeeb/mic-control-android/releases/download/v1.8.0/Mic-Control-1.8.0.apk) · [Try the menu](https://mic-control-android.vercel.app/#controls) · [Troubleshooting](../SUPPORT.md)

## Start with Quick mute

Open the signed APK and follow Android’s installation prompts. If you already have the official build, install the new release over it to keep your settings. [Verify a download](../SECURITY.md#verify-a-download)

Tap **Mute microphone** on the main screen. The status should change to **Muted**. Double tap the same button to switch back. The running service checks and reapplies the mute you set in Mic Control. A call app can have its own separate mute button.

## Mute protection

In **Settings → Mute protection** you can change three options. All three start enabled.

- **Double tap to unmute** gives you 1.5 seconds to confirm on the same control. It also applies when allowing mic access through Mic Control. Tapping once on the floating button and once on the home screen won’t unmute. Push to talk keeps its hold gesture.
- **Audio route protection** checks mute after a Bluetooth or wired device connects or disconnects, or the call changes audio devices. The service also checks periodically while it runs.
- **Mute alerts** warns you if mute or Hard Lock is interrupted or can’t be confirmed. Allow notifications and use **Alert sound & vibration** to adjust delivery. If an alert appears, check the mic in your call app too.

[View Mute protection](../docs/screenshots/protection.png) · [View Settings](../docs/screenshots/settings.png)

## Quick Settings tile

Open **Settings → Quick Settings tile** and add **Mic mute**. If Android doesn’t show an add prompt, swipe down twice, tap **Edit** and drag the tile into place. Unlock the phone to use it. Tap once to mute and double tap to unmute by default. When Hard Lock, a mic block or Push to talk is active, the tile opens Mic Control.

## Floating button

1. Tap **Show button** and grant display over other apps when Android asks.
2. Drag the button out of the way. Under **Customize**, choose **Snap to screen edge** or **Reset position**.
3. Select **Icon only** or **With label**, a mic icon, size, opacity and card color. The preview shows your choices.
4. Turn on **Hold for floating menu** to reach the shortcuts. Use the three dots in Push to talk mode.
5. In **Customize → Menu shortcuts**, use the switches to choose actions and the arrows to reorder them. Keep at least one shortcut. **Reset shortcuts** restores the original layout. Hard Lock appears when advanced controls are on.

Under **Settings**, enable **Keep floating after Recents clear** to keep the button when you dismiss the app from Recents. Android can still stop the service. After a reboot, open the app and tap **Show button** again.

[Explore the five shortcuts](https://mic-control-android.vercel.app/#controls)

## Push to talk

Choose **Customize → Button action → Push to talk**. Leave Android microphone access allowed and release Hard Lock first. Hold the floating mic or **Hold to talk** in the app. Release to mute again. Each hold lasts up to 30 seconds.

## Advanced controls

Start [Shizuku](https://shizuku.rikka.app/guide/setup/), enable **Settings → Advanced controls with Shizuku** and grant access when prompted. These controls depend on support for Android’s microphone privacy switch.

- **Block mic access** switches Android microphone privacy on. Use the access control again to allow the mic.
- **Hard Lock** checks for changes to the privacy switch and reapplies the block while the service and Shizuku are running. Choose **Release Hard Lock** and confirm to return to the previous state.
- **Check Hard Lock** means the app could not confirm the block. Reconnect Shizuku and check Android’s microphone access before relying on it.

Without Shizuku, use Android privacy settings to change the access switch yourself. Hardware microphone switches, call routing and Android telephony can affect the result.

## Touch Lock

Choose **Settings → Touch lock → Unlock gesture** before starting the shield. Enable **Mic Control Touch Lock** in Android Accessibility, return to Mic Control and tap **Lock touches**. You can also start it from the floating menu.

Use **Hold** or **3 taps** on the unlock button near the top of the screen to end the session. The shield pauses for Android’s lock screen. When you unlock the phone, the shield returns if the Accessibility service is still running.

## Per-app audio

Open **Settings → Per-app audio settings**, search for the app and select it. **Microphone permission** opens Android App info. **Notification sounds** opens notification settings. **Media volume** opens Android sound settings. Separate app volume depends on device support.

## Themes

Open **Settings → Theme**, choose a palette, then tap **Done**. Glacier, Graphite, Mauve and Amber use the system typeface. Instrument Serif, General Sans, Geist, Satoshi, Cal Sans and Inter each use their own font.

## End a session

**Hide floating** dismisses the button while keeping your mute state. **Quit app** asks for confirmation and restores the audio and privacy settings saved before Mic Control changed them. Reconnect Shizuku first if the app needs to restore microphone access.

[Back to Mic Control](../README.md)
