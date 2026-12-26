# Contributing to Mic Control

Use [Discussions](https://github.com/w-rakeeb/mic-control-android/discussions) for design ideas or usage questions. For a reproducible problem, check [open issues](https://github.com/w-rakeeb/mic-control-android/issues) first. See [Security](SECURITY.md) for private reports.

## Make a change

1. Branch from the latest `main`. Keep the change focused on one behavior or visual improvement.
2. Follow the [build guide](guides/build.md). Add a regression check when changing privacy parsing or menu geometry.
3. For Android changes, describe what you tested, including the Android version, audio route and whether Shizuku was enabled. For visual changes, include a screenshot without personal information.
4. For website changes, run `npm --prefix web test`. Recreate artwork only when the captures or artwork source change.
5. Explain the previous behavior, the change and any untested cases in the pull request. Mention new permissions or background behavior explicitly.

Keep signing keys, APKs, local caches, personal screenshots and device logs out of commits. The [code of conduct](CODE_OF_CONDUCT.md) applies to project discussions, reviews and issues.
