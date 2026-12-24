# RugOne Background Control

Android utility for RugOne Xever 7 / Android 16. Commands are executed through Shizuku using Android's ADB shell identity. Root access is not required.

## Requirements and first start
1. Install the official Shizuku app: https://shizuku.rikka.app/download/
2. On Android 11 or newer, enable Developer options and Wireless debugging.
3. Start Shizuku using its Wireless debugging pairing instructions. After a reboot, the Shizuku service usually needs to be started again.
4. Open RugOne Background Control and grant it Shizuku permission.

## Functions
- Run diagnostic commands and display their output and exit codes.
- Check the status of background-management system components.
- Enable or disable the system cleanup component for user 0 with a confirmation dialog.
- Run a post-reboot check to confirm that the component remains disabled and its service is not running.
- Disable `com.mediatek.duraspeed` for user 0.
- Set `screenoffclean false` and `policylevel 1`.
- Restore the package and the observed settings (`screenoffclean true`, `policylevel 6`).

## Important limitations
Shizuku provides ADB shell privileges, not unrestricted root. The app changes only the listed settings. The system cleanup component can be disabled for user 0; this is a broad change that may affect background behavior of any app. On the tested RugOne Xever 7, disabling the package did not immediately stop its already-running service; after reboot, the service query returned `(nothing)` and the package appeared in the disabled package list. This is a verified device result, not a guarantee for every firmware. Some manufacturer power-management settings may continue to operate. ScreenOffClean and PolicyLevel may reset after reboot.

The shell process bridge is implemented against Shizuku API 13.1.5. The app must be rebuilt if that API changes.

## Build
`gradle --no-daemon assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`
