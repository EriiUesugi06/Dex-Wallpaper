# OpenMotion — DeX Video Wallpaper

**Version:** 4.0 (Shizuku Beta)

OpenMotion is a standalone Android application that lets you use a local video as a live wallpaper on Samsung DeX. It uses Shizuku to apply the wallpaper to the external desktop without rooting the device.

## Features

- Video wallpapers for Samsung DeX
- Local video selection and preview
- Looping video playback
- Independent DeX wallpaper; the phone's home and lock screen wallpapers are not targeted
- No root, LSPosed, or bootloader unlock required
- No serial number or IMEI-based activation
- No account required; works offline once configured

## Requirements

- A Samsung device that supports DeX
- Android 11 or later for the computer-free Shizuku setup
- Shizuku installed and running in ADB mode
- A compatible Samsung One UI firmware
- A local video file supported by Android's media decoder (MP4 with H.264 is recommended)

**Tested device:** Samsung Galaxy Z Fold4 (SM-F936N), One UI 8, Android 16.

Other Samsung devices and One UI versions have not yet been verified. Installing the APK successfully does not guarantee that the DeX wallpaper feature is supported.

## Installation

1. Download and install the OpenMotion 4.0 Shizuku Beta APK.
2. Install [Shizuku](https://shizuku.rikka.app/) from its official distribution source.
3. If Android blocks APK installation, allow installation from the trusted app you are using to open the APK.

## First-time Shizuku setup

1. Open Settings > About phone > Software information.
2. Tap Build number seven times to enable Developer options if they are not already enabled.
3. Open Developer options and enable Wireless debugging while connected to Wi-Fi.
4. Open Shizuku and follow its **Start via wireless debugging** pairing instructions.
5. Start Shizuku and check that its main screen reports that the service is running.

For detailed pairing instructions, see the [official Shizuku user manual](https://shizuku.rikka.app/guide/setup/).

## Applying a DeX video wallpaper

1. Connect the phone to an external monitor and start Samsung DeX.
2. Open OpenMotion.
3. Tap **Choose video** and select a local video file.
4. Tap **Apply to DeX via Shizuku**.
5. When Shizuku requests permission, choose **Allow**.
6. Return to the DeX desktop and check that the video is playing.

A computer is not required for this procedure when Shizuku is started successfully using wireless debugging.

## Troubleshooting

| Problem | Suggested action |
| --- | --- |
| Shizuku not running | Open Shizuku, start the service, and return to OpenMotion. |
| Permission denied | Open Shizuku and authorize OpenMotion under its authorized applications. |
| DeX wallpaper resets after disconnecting or reconnecting | Reconnect DeX and tap Apply to DeX via Shizuku again. |
| Blank or gray wallpaper | Try a supported H.264 MP4 video, reconnect DeX, and reapply the wallpaper. |
| Firmware unsupported or request rejected | The Samsung-specific wallpaper interface may differ on your device. This beta is not guaranteed to work on every One UI version. |

## Important notes

- Shizuku must be started again after restarting the phone. The selected video remains stored by OpenMotion unless its data is cleared or the application is uninstalled.
- Shizuku is only used to apply the DeX wallpaper. Video playback is handled by OpenMotion's Android wallpaper service.
- Live video wallpapers may increase power consumption and temperature.
- This is an experimental beta. Compatibility, behavior after reconnecting DeX, and long-term stability may differ between devices.

## Privacy and credits

OpenMotion does not require an account, device serial number, or IMEI for activation. It stores the selected video locally and does not require Internet access.

OpenMotion integrates the open-source [Shizuku API](https://github.com/RikkaApps/Shizuku-API) by RikkaApps (MIT license). Shizuku is a separate application. Samsung DeX is a Samsung product; OpenMotion is an independent project and is not affiliated with Samsung.


## Building from source (Windows)

Requirements: Android SDK Platform 34, Android Build Tools 34.0.0, JDK 11 or later, and the official Shizuku API 13.1.5 AAR dependencies from Maven Central.

Download these four AAR files into one folder:

- [api-13.1.5.aar](https://repo.maven.apache.org/maven2/dev/rikka/shizuku/api/13.1.5/api-13.1.5.aar)
- [provider-13.1.5.aar](https://repo.maven.apache.org/maven2/dev/rikka/shizuku/provider/13.1.5/provider-13.1.5.aar)
- [aidl-13.1.5.aar](https://repo.maven.apache.org/maven2/dev/rikka/shizuku/aidl/13.1.5/aidl-13.1.5.aar)
- [shared-13.1.5.aar](https://repo.maven.apache.org/maven2/dev/rikka/shizuku/shared/13.1.5/shared-13.1.5.aar)

From the source folder in PowerShell:

```powershell
.\build.ps1 -Sdk "C:\Android\Sdk" -Jdk "C:\Java\jdk-11" -Dependencies "C:\path\to\aars"
```

Replace the example paths with the actual installation directories. The script creates `build/OpenMotion.apk` using a local development signing key if no key is supplied. This archive does not contain the original signing key. Android requires the same signing key to update an existing installation; uninstalling an existing installation removes its locally stored settings and video.

The manual build was successfully performed with the Shizuku 13.1.5 AARs. The compiler can report missing AndroidX annotation warnings; the APK was signed, installed and tested successfully on Fold4. Use the official dependencies, not modified AARs.

## Source structure

- `MainActivity.java` — video selection, preview and user interface
- `MotionService.java` — live video wallpaper playback
- `ShizukuSetup.java` — Shizuku permission handling and connection
- `DexSetupUserService.java` — narrow privileged operation to apply DeX wallpaper
- `AndroidManifest.xml` — Android component and permission declarations
- `build.ps1` — local APK build script

No external ADB setup script is required for normal operation with Shizuku.
