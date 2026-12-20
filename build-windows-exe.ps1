[CmdletBinding()]
param([string]$GradleCommand = "gradle", [string]$Version = "0.1.1")
if ($Version -notmatch "^\d+\.\d+\.\d+$") { throw "Invalid version: $Version" }
$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
$launcherDir = Join-Path $root "launcher"
$installLib = Join-Path $launcherDir "build\install\launcher\lib"
$appImageDir = Join-Path $launcherDir "build\app-image"
$outputDir = Join-Path $launcherDir "build\installer"

function Fail([string]$Message) {
    Write-Error $Message
    exit 1
}

if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    Fail "Java 25 is required. Install a 64-bit JDK 25 and add its bin directory to PATH."
}
$javaVersionText = (& java -XshowSettings:properties -version 2>&1 | Select-String "java.specification.version" | Select-Object -First 1).ToString()
if ($javaVersionText -notmatch "=\s*25(?:\s|$)") {
    Fail "Java 25 is required. Detected: $javaVersionText"
}
if (-not (Get-Command jpackage -ErrorAction SilentlyContinue)) {
    Fail "jpackage was not found. Make sure a full JDK 25 (not a JRE) is installed and its bin directory is on PATH."
}
if (-not (Get-Command $GradleCommand -ErrorAction SilentlyContinue)) {
    Fail "Gradle was not found. Install Gradle 9.8.0 and add it to PATH, or pass -GradleCommand with its full path."
}

$wixBin = $null
$candle = Get-Command candle.exe -ErrorAction SilentlyContinue
$light = Get-Command light.exe -ErrorAction SilentlyContinue
if ($candle -and $light) {
    $wixBin = Split-Path $candle.Source
} else {
    $wixRoots = @(
        "C:\Program Files (x86)\WiX Toolset v3.11\bin",
        "C:\Program Files (x86)\WiX Toolset v3.14\bin",
        "C:\Program Files\WiX Toolset v3.11\bin",
        "C:\Program Files\WiX Toolset v3.14\bin"
    )
    foreach ($candidate in $wixRoots) {
        if ((Test-Path (Join-Path $candidate "candle.exe")) -and (Test-Path (Join-Path $candidate "light.exe"))) {
            $wixBin = $candidate
            break
        }
    }
}
if (-not $wixBin) {
    Fail "WiX Toolset 3.x was not found. Install WiX Toolset 3.x, then reopen PowerShell."
}
$env:PATH = "$wixBin;$env:PATH"

Push-Location $root
try {
    Write-Host "Building the launcher distribution..." -ForegroundColor Cyan
    & $GradleCommand :launcher:clean :launcher:installDist --no-daemon
    if ($LASTEXITCODE -ne 0) { Fail "Gradle launcher build failed with exit code $LASTEXITCODE." }

    if (-not (Test-Path $installLib)) { Fail "Gradle did not create the launcher runtime directory: $installLib" }
    $mainJar = Get-ChildItem $installLib -Filter "launcher-*.jar" -File |
        Where-Object { $_.Name -notmatch "(sources|javadoc)" } |
        Select-Object -First 1
    if (-not $mainJar) { Fail "Launcher main JAR was not produced in $installLib." }

    New-Item -ItemType Directory -Force -Path $appImageDir, $outputDir | Out-Null
    $appImage = Join-Path $appImageDir "OverDrive"
    if (Test-Path $appImage) { Remove-Item -Recurse -Force $appImage }

    $icon = Join-Path $launcherDir "build\overdrive.ico"
    & java (Join-Path $launcherDir "src\main\java\com\overdrive\launcher\BrandIcon.java") $icon
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $icon)) { Fail "Could not generate launcher icon." }

    Write-Host "Packaging the self-update app image..." -ForegroundColor Cyan
    $imageArgs = @("--type","app-image","--input",$installLib,"--dest",$appImageDir,"--name","OverDrive","--app-version",$Version,"--vendor","OGBONEX","--description","OverDrive Minecraft Java Launcher","--icon",$icon,"--main-jar",$mainJar.Name,"--main-class","com.overdrive.launcher.OverdriveLauncher")
    & jpackage @imageArgs
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $appImage)) { Fail "jpackage could not create the app image." }

    $updateZip = Join-Path $outputDir "overdrive-launcher-windows-app-image.zip"
    if (Test-Path $updateZip) { Remove-Item -Force $updateZip }
    Compress-Archive -Path $appImage -DestinationPath $updateZip -Force

    Write-Host "Creating the Windows installer..." -ForegroundColor Cyan
    $exeArgs = @("--type","exe","--input",$installLib,"--dest",$outputDir,"--name","OverDrive","--app-version",$Version,"--vendor","OGBONEX","--description","OverDrive Minecraft Java Launcher","--icon",$icon,"--main-jar",$mainJar.Name,"--main-class","com.overdrive.launcher.OverdriveLauncher","--win-menu","--win-shortcut","--win-dir-chooser","--win-per-user-install","--win-upgrade-uuid","7f5b90b1-6d6d-4b2d-8c2d-83a53c62d84a")
    & jpackage @exeArgs
    if ($LASTEXITCODE -ne 0) { Fail "jpackage Windows installer creation failed with exit code $LASTEXITCODE." }

    $installer = Get-ChildItem $outputDir -Filter "*.exe" -File |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $installer) { Fail "No Windows installer EXE was produced." }

    $digest = (Get-FileHash -LiteralPath $installer.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
    Set-Content -NoNewline -Encoding ascii -Path ($installer.FullName + ".sha256") -Value ($digest + "  " + $installer.Name)

    Write-Host ""
    Write-Host "Build completed successfully." -ForegroundColor Green
    Write-Host "Installer: $($installer.FullName)"
    Write-Host "SHA-256:   $($installer.FullName).sha256"
    Write-Host "Update:    $updateZip"
} finally {
    Pop-Location
}
