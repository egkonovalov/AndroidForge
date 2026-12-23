# RugOne Background Control

Android helper for RugOne Xever 7 / Android 16. This build is designed as a command clipboard for ADB AppControl on the phone.

## Functions
- Copy diagnostic commands one at a time or as a block.
- Copy the commands to disable `com.mediatek.duraspeed` and set `screenoffclean false`, `policylevel 1`.
- Copy restore commands for the observed device defaults.
- No Shizuku or root required by this helper.

## Important limitation
The app only copies commands to the clipboard. The user must open ADB AppControl and execute them in its ADB Shell. An ordinary Android app cannot borrow ADB privileges from ADB AppControl automatically.
PriScreenOffKiller and MBrain are diagnostic-only; disabling them safely without root is not supported.

## Build
`gradle --no-daemon assembleDebug`
APK: `app/build/outputs/apk/debug/app-debug.apk`
