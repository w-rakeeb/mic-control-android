# Build and test Mic Control

## Android app

Use Windows, PowerShell, JDK 21, Android SDK Platform 36 and Android SDK Build-Tools 36.0.0. Start in the repository root and substitute your local paths.

```powershell
.\Build.ps1 -Sdk 'C:\Android\Sdk' -Jdk 'C:\Java\jdk-21'
```

On the first build, [Build.ps1](../Build.ps1) downloads the Shizuku libraries from Maven Central and the General Sans and Satoshi archives from Fontshare. It caches them in `work`, compiles Android resources and Java, runs the [privacy and radial menu tests](../source/test/PrivacyTest.java), signs the APK and verifies the signature.

| Path | Purpose |
| --- | --- |
| [source/java](../source/java/com/wrakeeb/miccontrol) | Activity, controller, overlay services and Shizuku bridge |
| [source/res](../source/res) | Icons, animations, strings and service configuration |
| [source/AndroidManifest.xml](../source/AndroidManifest.xml) | Package, SDK levels and permissions |
| `release\Mic Control.apk` | Signed local APK |
| `work\local-install.p12` | Local signing key created on the first build |

Keep your signing key private and backed up. A build signed with a different key cannot update the official release. Test local builds on an emulator or separate test device to preserve your installed app and settings.

## Device checks

Try Quick mute on a test call and check what the other participant hears. Verify that push to talk mutes again on release. If you change the overlay, check both screen edges, rotation, Recents and a screen lock/unlock cycle. Confirm the configured gesture releases Touch Lock. Finish with **Quit app** and check that the original audio settings return.

## Website and README artwork

The site serves [docs](../docs) directly. With Node.js 20.9 or later and Chrome installed, run these commands from the repository root. Set `CHROME_PATH` if Chrome is outside the standard Windows location.

```powershell
npm --prefix web ci
npm --prefix web run art
npm --prefix web test
```

The artwork scripts use the real Android screenshots under [docs/screenshots](../docs/screenshots) to generate the site artwork, release QR code and [GitHub banner](../showcase/mic-control.png). The renderer draws at 6× and exports at 4×, with a 2× social preview. It generates the PNG icons from the [launcher SVG](../docs/assets/mic.svg). Browser tests cover full-resolution previews, the gallery, keyboard navigation, dialogs, QR destination and download links at six widths.

[Contributing](../CONTRIBUTING.md) · [Back to Mic Control](../README.md)
