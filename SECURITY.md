# Security

## Report a vulnerability privately

[Open a private security report](https://github.com/w-rakeeb/mic-control-android/security/advisories/new) for a suspected privacy bypass, unexpected microphone access or a way to misuse the overlay or Shizuku integration.

Include the Mic Control version, phone model, Android version, settings needed to reproduce the behavior, and what you observed. Use a test account or test call. Remove personal audio, phone numbers, credentials, pairing codes and device identifiers.

Use [public issues](https://github.com/w-rakeeb/mic-control-android/issues/new/choose) for ordinary bugs. Keep sensitive reproduction details in the private report.

## Verify a download

Download the APK and its `SHA256SUMS.txt` from the [same GitHub release](https://github.com/w-rakeeb/mic-control-android/releases/latest). For version 1.8.0, open PowerShell in the download folder.

```powershell
Get-FileHash .\Mic-Control-1.8.0.apk -Algorithm SHA256
Get-Content .\SHA256SUMS.txt
```

Compare the two hashes. If they differ, discard the downloaded file and check the release page.

If you have Android SDK Build-Tools installed, run the following from a terminal where `apksigner` is on your path.

```powershell
apksigner verify --print-certs .\Mic-Control-1.8.0.apk
```

The official 1.0.0, 1.7.2 and 1.8.0 APKs have the following signing certificate SHA-256 fingerprint.

```text
d5d5a5c1e1776e5d17c880d16dec8351aeb5211e28088c8bf64dac63966ed5d1
```

[Privacy and permissions](PRIVACY.md) · [Support](SUPPORT.md)
