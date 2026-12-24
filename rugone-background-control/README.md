# RugOne Background Control

Android utility for RugOne Xever 7 / Android 16. Commands are executed by the app through Shizuku using Android's ADB shell identity. Root is not required.

## Requirements and first start
1. Install the official Shizuku app: https://shizuku.rikka.app/download/
2. On Android 11 or newer, enable Developer options and Wireless debugging.
3. Start Shizuku using its Wireless debugging pairing instructions. After a reboot, the Shizuku service usually needs to be started again.
4. Open RugOne Background Control and grant it Shizuku permission.

## Functions
- Run diagnostic commands and display their output and exit codes.
- Enable or disable `com.pri.screenoff.killer` for user 0 with a confirmation dialog.
- Run a dedicated post-reboot check: confirm `com.pri.screenoff.killer` appears in `pm list packages -d` and its service query returns `(nothing)`; inspect Android exit reasons for HTC Weather Clock and HTC Calendar.
- Document the verified RugOne Xever 7 state: after disabling the package for user 0 and rebooting, the package remains disabled and the killer service is not running.
- Disable `com.mediatek.duraspeed` for user 0.
- Set `screenoffclean false` and `policylevel 1`.
- Restore the package and the observed settings (`screenoffclean true`, `policylevel 6`).

## Important limitations
Shizuku provides ADB shell privileges, not unrestricted root. The app only changes the DuraSpeed settings verified on the target device. MBrain remains diagnostic-only. PriScreenOffKiller can be disabled for user 0, but it is a broad OEM cleanup component: disabling it affects all apps, not only HTC widgets. On the tested RugOne Xever 7, disabling the package did not immediately stop its already-running service; after reboot, `dumpsys activity services com.pri.screenoff.killer` returned `(nothing)` and `pm list packages -d` listed the package as disabled. This is a verified device result, not a guarantee for every firmware. On this device, ScreenOffClean and PolicyLevel may reset after reboot.

The shell process bridge is implemented against Shizuku API 13.1.5. The app must be rebuilt if that API changes.

## Build
`gradle --no-daemon assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`
