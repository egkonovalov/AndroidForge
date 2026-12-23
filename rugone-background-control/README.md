# RugOne Background Control

Android helper for RugOne Xever 7 / Android 16. Uses Shizuku shell identity; root is not required.

## Functions
- Diagnose DuraSpeed and the known PriScreenOffKiller service.
- Disable `com.mediatek.duraspeed`.
- Apply `screenoffclean false` and `policylevel 1`.
- Restore the observed device defaults: enable DuraSpeed, `screenoffclean true`, `policylevel 6`.
- Does not disable PriScreenOffKiller, MBrain, or unknown OEM services.

## Requirements
- Android 8.0+.
- Shizuku installed, started, and permission granted to this app.
- On non-root devices Shizuku must be restarted after reboot using Wireless debugging. The app does not run privileged commands automatically at boot.

## Build
`gradle --no-daemon assembleDebug`
APK: `app/build/outputs/apk/debug/app-debug.apk`

## Safety
The shell service accepts only a strict allow-list of commands. The UI does not expose arbitrary shell execution.
