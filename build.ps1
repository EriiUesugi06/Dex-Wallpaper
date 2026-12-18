param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Keystore = "",
    [string]$Alias = "openmotion",
    [string]$Dependencies = "$env:USERPROFILE\Downloads"
)
$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
if (!$Sdk -or !$Jdk) { throw "Pass -Sdk and -Jdk (Android SDK with API 34 / Build Tools 34.0.0, JDK 11+)." }
$env:JAVA_HOME = $Jdk
$bt = Join-Path $Sdk "build-tools\34.0.0"
$jar = Join-Path $Sdk "platforms\android-34\android.jar"
New-Item -ItemType Directory -Force build\classes,build\gen,build\dex,build\deps | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$libs=@()
foreach($name in @("api","provider","aidl","shared")){
    $aar=Join-Path $Dependencies "$name-13.1.5.aar"
    if(!(Test-Path $aar)){throw "Missing official Shizuku SDK: $aar"}
    $dest=Join-Path $PSScriptRoot "build\deps\$name.jar"
    $zip=[System.IO.Compression.ZipFile]::OpenRead($aar)
    try {
        $entry=$zip.GetEntry("classes.jar")
        if(!$entry){throw "No classes.jar in $aar"}
        [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$dest,$true)
    }finally{$zip.Dispose()}
    $libs+=$dest
}
$cp=(@($jar)+$libs) -join ';'
function Assert-Exit($step) { if ($LASTEXITCODE -ne 0) { throw "$step failed ($LASTEXITCODE)" } }
& "$bt\aapt2.exe" compile --dir res -o build\res.zip; Assert-Exit compile
& "$bt\aapt2.exe" link -o build\base.apk -I $jar --manifest AndroidManifest.xml --java build\gen --min-sdk-version 29 --target-sdk-version 34 build\res.zip; Assert-Exit link
$sources = @(Get-ChildItem src,build\gen -Recurse -Filter *.java | ForEach-Object FullName)
& "$Jdk\bin\javac.exe" -encoding UTF-8 -source 8 -target 8 -cp $cp -d build\classes @sources; Assert-Exit javac
& "$Jdk\bin\jar.exe" cf build\classes.jar -C build\classes .; Assert-Exit jar
& "$bt\d8.bat" --lib $jar --min-api 29 --output build\dex build\classes.jar @libs; Assert-Exit d8
Copy-Item build\base.apk build\unsigned.apk -Force
& "$Jdk\bin\jar.exe" uf build\unsigned.apk -C build\dex classes.dex; Assert-Exit package
& "$bt\zipalign.exe" -f 4 build\unsigned.apk build\aligned.apk; Assert-Exit zipalign
if (!$Keystore) {
    $Keystore = Join-Path $PSScriptRoot "build\local-signing.jks"
    if (!(Test-Path $Keystore)) {
        & "$Jdk\bin\keytool.exe" -genkeypair -keystore $Keystore -storepass android -keypass android -alias $Alias -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Local Development"; Assert-Exit keytool
    }
    & "$bt\apksigner.bat" sign --ks $Keystore --ks-pass pass:android --key-pass pass:android --ks-key-alias $Alias --out build\OpenMotion.apk build\aligned.apk; Assert-Exit sign
} else {
    & "$bt\apksigner.bat" sign --ks $Keystore --ks-pass pass:android --key-pass pass:android --ks-key-alias $Alias --out build\OpenMotion.apk build\aligned.apk; Assert-Exit sign
}
& "$bt\apksigner.bat" verify --verbose build\OpenMotion.apk; Assert-Exit verify

