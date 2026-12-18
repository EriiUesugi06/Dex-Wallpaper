param(
    [string]$Adb = "adb",
    [string]$Serial = "",
    [ValidateSet("apply","status")] [string]$Action = "apply"
)
$ErrorActionPreference = "Stop"
$selector=@()
if($Serial){$selector=@("-s",$Serial)}
function Invoke-Adb {
    & $Adb @selector @args
    if($LASTEXITCODE -ne 0){throw "ADB command failed: $LASTEXITCODE"}
}
$state = Invoke-Adb get-state
if($state -ne "device"){throw "Connect one device and authorize USB or wireless debugging. For multiple devices use -Serial."}
$uid=Invoke-Adb shell am get-current-user
if("$uid".Trim() -notmatch '^\d+$'){throw "Cannot determine active Android user"}
$user="$uid".Trim()
if($Action -eq "apply"){
    Invoke-Adb install -r (Join-Path $PSScriptRoot "OpenMotion-Wallpaper-v3.1.apk")
}
Invoke-Adb push (Join-Path $PSScriptRoot "dex-setup.jar") /data/local/tmp/openmotion-dex-setup.jar
Invoke-Adb shell "CLASSPATH=/data/local/tmp/openmotion-dex-setup.jar app_process /system/bin DexWallpaperSetup $Action $user"


