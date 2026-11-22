<#
  Space Shooter X build script (no external build tools; needs JDK 25+; found via JAVA_HOME, PATH or the usual install folders).

  ./make.ps1 build     Compile the game into build/classes and build/space-shooter-x.jar
  ./make.ps1 run       Build and launch the game
  ./make.ps1 test      Build and run the automated checks (asset load, screen renders, stage simulations)
  ./make.ps1 shots     Build and render every screen to build/shots/*.png
  ./make.ps1 bench     Build and measure frame time of a heavy combat scene
  ./make.ps1 package   Build a standalone Windows app (build/dist/Space Shooter X/Space Shooter X.exe + zip)
  ./make.ps1 clean     Delete build/
#>
param([string]$Task = "run")

$ErrorActionPreference = "Stop"
$Root    = $PSScriptRoot
$Build   = Join-Path $Root "build"
$Classes = Join-Path $Build "classes"
$DevCls  = Join-Path $Build "dev-classes"
$Jar     = Join-Path $Build "space-shooter-x.jar"
$Version = "2.0.0"
$MainClass = "com.spaceshooterx.core.Main"

function Find-Jdk {
    # Java 25+ is required: controller support calls XInput through the Foreign Function API.
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $onPath = Get-Command javac -ErrorAction SilentlyContinue
    if ($onPath) { $candidates += (Split-Path (Split-Path $onPath.Source)) }
    foreach ($base in "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Java", "C:\Program Files\Microsoft", "C:\Program Files\Zulu") {
        if (Test-Path $base) { $candidates += (Get-ChildItem $base -Directory | Sort-Object Name -Descending | ForEach-Object FullName) }
    }
    foreach ($c in $candidates) {
        $release = Join-Path $c "release"
        if (-not (Test-Path (Join-Path $c "bin\javac.exe")) -or -not (Test-Path $release)) { continue }
        $m = Select-String -Path $release -Pattern '^JAVA_VERSION="(\d+)'
        if ($m -and [int]$m.Matches[0].Groups[1].Value -ge 25) { return $c }
    }
    throw "JDK 25 or newer not found. Install Temurin 25 (https://adoptium.net) or set JAVA_HOME."
}

$JdkBin   = Join-Path (Find-Jdk) "bin"
$Javac    = Join-Path $JdkBin "javac.exe"
$JarTool  = Join-Path $JdkBin "jar.exe"
$Java     = Join-Path $JdkBin "java.exe"
$JPackage = Join-Path $JdkBin "jpackage.exe"
$Native   = "--enable-native-access=ALL-UNNAMED"

function Invoke-Checked([string]$exe, [string[]]$argv) {
    # Native tools write warnings to stderr; only the exit code decides success.
    $saved = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & $exe @argv 2>&1 | ForEach-Object { "$_" }
    } finally {
        $ErrorActionPreference = $saved
    }
    if ($LASTEXITCODE -ne 0) { throw "$exe failed with exit code $LASTEXITCODE" }
}

function Build-Game {
    if (Test-Path $Classes) { Remove-Item -Recurse -Force $Classes }
    New-Item -ItemType Directory -Force $Classes | Out-Null
    $sources = Get-ChildItem -Recurse (Join-Path $Root "src/main/java") -Filter *.java | ForEach-Object { $_.FullName }
    $argFile = Join-Path $Build "sources.txt"
    $sources | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content -Encoding ascii $argFile
    Invoke-Checked $Javac @("--release", "25", "-encoding", "UTF-8", "-Xlint:all,-serial,-this-escape", "-d", $Classes, "@$argFile")
    Copy-Item -Recurse -Force (Join-Path $Root "src/main/resources/*") $Classes
    if (Test-Path $Jar) { Remove-Item -Force $Jar }
    $manifest = Join-Path $Build "manifest.txt"
    "Enable-Native-Access: ALL-UNNAMED" | Set-Content -Encoding ascii $manifest
    Invoke-Checked $JarTool @("--create", "--file", $Jar, "--manifest", $manifest, "--main-class", $MainClass, "-C", $Classes, ".")
    Write-Host "Built $Jar"
}

function Build-Dev {
    if (Test-Path $DevCls) { Remove-Item -Recurse -Force $DevCls }
    New-Item -ItemType Directory -Force $DevCls | Out-Null
    $sources = Get-ChildItem -Recurse (Join-Path $Root "src/dev/java") -Filter *.java | ForEach-Object { $_.FullName }
    $argFile = Join-Path $Build "dev-sources.txt"
    $sources | ForEach-Object { '"' + ($_ -replace '\\', '/') + '"' } | Set-Content -Encoding ascii $argFile
    Invoke-Checked $Javac @("--release", "25", "-encoding", "UTF-8", "-cp", $Classes, "-d", $DevCls, "@$argFile")
}

function Invoke-Dev([string]$cls, [string[]]$extra) {
    Build-Game; Build-Dev
    $cp = "$Classes;$DevCls"
    Invoke-Checked $Java (@($Native, "-Djava.awt.headless=true", "-Dssx.profileDir=$Build/test-profile", "-cp", $cp, $cls) + $extra)
}

New-Item -ItemType Directory -Force $Build | Out-Null
switch ($Task) {
    "build"   { Build-Game }
    "run"     { Build-Game; Invoke-Checked $Java @("-jar", $Jar) }
    "test"    { Invoke-Dev "com.spaceshooterx.dev.SelfTest" @() }
    "shots"   { Invoke-Dev "com.spaceshooterx.dev.Screenshots" @("$Build/shots") }
    "bench"   { Build-Game; Build-Dev; Invoke-Checked $Java @($Native, "-Dssx.profileDir=$Build/test-profile", "-cp", "$Classes;$DevCls", "com.spaceshooterx.dev.Bench") }
    "package" {
        Build-Game
        $dist = Join-Path $Build "dist"
        if (Test-Path $dist) { Remove-Item -Recurse -Force $dist }
        $pkgIn = Join-Path $Build "pkg-input"
        if (Test-Path $pkgIn) { Remove-Item -Recurse -Force $pkgIn }
        New-Item -ItemType Directory -Force $pkgIn | Out-Null
        Copy-Item $Jar $pkgIn
        $icon = Join-Path $Build "icon/app.ico"
        Invoke-Checked $Java @("-cp", $Classes, "com.spaceshooterx.gfx.IconExport", $icon)
        Invoke-Checked $JPackage @(
            "--type", "app-image",
            "--name", "Space Shooter X",
            "--app-version", $Version,
            "--vendor", "Danish",
            "--description", "Space Shooter X - Galactic Defense",
            "--input", $pkgIn,
            "--main-jar", "space-shooter-x.jar",
            "--main-class", $MainClass,
            "--icon", $icon,
            "--java-options", "-Dsun.java2d.uiScale=1",
            "--java-options", $Native,
            "--java-options", "-Xms128m",
            "--java-options", "-XX:+UseZGC",
            "--dest", $dist)
        $zip = Join-Path $Build "Space-Shooter-X-$Version-windows.zip"
        if (Test-Path $zip) { Remove-Item -Force $zip }
        Compress-Archive -Path (Join-Path $dist "Space Shooter X") -DestinationPath $zip
        Write-Host "App:  $dist\Space Shooter X\Space Shooter X.exe"
        Write-Host "Zip:  $zip"
    }
    "clean"   { if (Test-Path $Build) { Remove-Item -Recurse -Force $Build } }
    default   { throw "Unknown task '$Task'. Use build, run, test, shots, bench, package or clean." }
}
