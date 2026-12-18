# OpenMotion Wallpaper 3.1 (wallpaper only)
Independent video wallpaper for Samsung DeX, with Glass Dock removed completely. No overlay or foreground service permissions, no serial/IMEI lock, root, LSPosed, or network access. The APK upgrades OpenMotion 3.0 beta and retains the imported video.
Tested on Galaxy Z Fold4 SM-F936N, Android 16 / One UI 8. Logcat confirmed video decoding and frame rendering on external display 12 after upgrading to this APK.

## Install and recover wallpaper
1. Connect DeX and authorize ADB (USB or wireless debugging).
2. From the extracted folder run:
   powershell -ExecutionPolicy Bypass -File .\Setup-DeX.ps1
   If adb is not on PATH add -Adb "C:\path\to\adb.exe"; if multiple devices are listed add -Serial with the target ADB ID.
3. Open OpenMotion and choose a video. It loops without audio and pauses when the desktop is hidden.
4. If Samsung resets the DeX wallpaper after reconnecting a display, rerun Setup-DeX.ps1. The tool checks and targets only DeX HOME, leaving the phone wallpaper component and lock wallpaper untargeted.
5. To restore a normal wallpaper, choose an image from DeX wallpaper settings.

This APK is test-signed and supports installation on Android 10+, but the setup tool uses the verified Samsung One UI 8 wallpaper interface. Other firmware versions may be incompatible. Glass Dock and all overlay-related permissions were removed.
