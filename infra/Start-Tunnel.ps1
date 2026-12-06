# Exposes the local API through a temporary Cloudflare tunnel (trycloudflare.com)
# and builds the debug APK with that address, so a phone on any network can reach it.
# Run it through Start-FermApp-Online.bat. Closing the window stops the tunnel.
param(
    [int]$Port = 4000,
    [switch]$NoBuild
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$local = "http://localhost:$Port"

function Test-Health([string]$url) {
    try {
        $r = Invoke-WebRequest -Uri "$url/health" -UseBasicParsing -TimeoutSec 5
        return $r.StatusCode -eq 200
    } catch {
        return $false
    }
}

# 1. cloudflared: from PATH, otherwise downloaded once into build\tools.
$cloudflared = (Get-Command cloudflared -ErrorAction SilentlyContinue).Source
if (-not $cloudflared) {
    $cloudflared = Join-Path $root 'build\tools\cloudflared.exe'
    if (-not (Test-Path $cloudflared)) {
        Write-Host 'Downloading cloudflared...'
        New-Item -ItemType Directory -Force (Split-Path $cloudflared) | Out-Null
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        Invoke-WebRequest -UseBasicParsing -OutFile $cloudflared `
            -Uri 'https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe'
    }
}

# 2. The local server: started in its own window when it is not running yet.
if (-not (Test-Health $local)) {
    Write-Host 'The server is not running. Starting it (the first start downloads the dependencies)...'
    Start-Process cmd -ArgumentList '/k', 'cd apps\api && mvnw.cmd -q spring-boot:test-run -Dspring-boot.run.main-class=com.fermapp.api.DevLocalKt' `
        -WorkingDirectory $root
    $deadline = (Get-Date).AddMinutes(10)
    while (-not (Test-Health $local)) {
        if ((Get-Date) -gt $deadline) { throw "The server did not answer at $local/health within 10 minutes." }
        Start-Sleep -Seconds 3
    }
}
Write-Host "Server OK at $local"

# 3. The tunnel. cloudflared prints the public address in its log.
$logDir = Join-Path $root 'build\tunnel'
New-Item -ItemType Directory -Force $logDir | Out-Null
$log = Join-Path $logDir 'cloudflared.log'
Remove-Item (Join-Path $logDir 'url.txt') -ErrorAction SilentlyContinue

# Account-less tunnels are rate limited (status 429): try again with a growing pause.
$tunnel = $null
$publicUrl = $null
$waits = 0, 20, 40, 60, 90, 120
foreach ($wait in $waits) {
    if ($wait -gt 0) {
        Write-Host "Cloudflare refused the tunnel (often a temporary limit). New try in $wait s..."
        Start-Sleep -Seconds $wait
    }
    Remove-Item $log -ErrorAction SilentlyContinue
    $tunnel = Start-Process $cloudflared -ArgumentList 'tunnel', '--no-autoupdate', '--url', $local `
        -RedirectStandardError $log -RedirectStandardOutput (Join-Path $logDir 'cloudflared.out') `
        -NoNewWindow -PassThru
    $deadline = (Get-Date).AddMinutes(1)
    while (-not $publicUrl -and -not $tunnel.HasExited -and (Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 1
        if (Test-Path $log) {
            $m = Select-String -Path $log -Pattern 'https://[a-z0-9-]+\.trycloudflare\.com' | Select-Object -First 1
            if ($m) { $publicUrl = $m.Matches[0].Value }
        }
    }
    if ($publicUrl) { break }
    if (-not $tunnel.HasExited) { Stop-Process -Id $tunnel.Id -Force }
}
if (-not $publicUrl) {
    Get-Content $log -Tail 5 -ErrorAction SilentlyContinue | Write-Host
    throw "No tunnel after $($waits.Count) tries. The APK was NOT rebuilt. Wait a few minutes and start again. Log: $log"
}

try {

    # The new name takes a few seconds to resolve.
    Write-Host "Tunnel: $publicUrl (waiting for it to answer...)"
    $deadline = (Get-Date).AddMinutes(2)
    while (-not (Test-Health $publicUrl)) {
        if ((Get-Date) -gt $deadline) { Write-Warning 'The tunnel does not answer yet; building anyway.'; break }
        Start-Sleep -Seconds 3
    }
    Set-Content -Path (Join-Path $logDir 'url.txt') -Value $publicUrl -Encoding ascii

    # 4. The APK with the tunnel address; installed too when a phone is connected over USB.
    if (-not $NoBuild) {
        $task = ':composeApp:assembleDebug'
        $adb = (Get-Command adb -ErrorAction SilentlyContinue).Source
        if (-not $adb) {
            # adb is usually not on PATH: take it from the SDK named in local.properties.
            $sdkLine = Get-Content (Join-Path $root 'local.properties') -ErrorAction SilentlyContinue | Where-Object { $_ -like 'sdk.dir=*' } | Select-Object -First 1
            $sdk = if ($sdkLine) { $sdkLine.Substring(8) -replace '\\\\', '\' -replace '\\:', ':' } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
            $candidate = Join-Path $sdk 'platform-tools\adb.exe'
            if (Test-Path $candidate) { $adb = $candidate }
        }
        if ($adb) {
            $devices = & $adb devices | Select-String -Pattern "`tdevice$"
            if ($devices) { $task = ':composeApp:installDebug' }
        }
        & (Join-Path $root 'gradlew.bat') $task "-Pfermapp.apiUrl=$publicUrl"
        if ($LASTEXITCODE -ne 0) { throw 'The Gradle build failed.' }
        Write-Host ''
        Write-Host "APK: $root\Aplicatie\FermApp.apk"
        Start-Process explorer.exe -ArgumentList "/select,`"$root\Aplicatie\FermApp.apk`""
        if ($task -eq ':composeApp:installDebug') {
            Write-Host 'Installed on the connected phone.'
        } else {
            Write-Host 'No phone connected over USB: install this APK on the phone yourself (replace the old one).'
        }
    }

    Write-Host ''
    Write-Host "The app talks to $publicUrl"
    Write-Host 'Keep this window and the server window open. The address changes at every start, so the APK must be rebuilt each time.'
    Write-Host 'Press Ctrl+C or close the window to stop the tunnel.'
    Wait-Process -Id $tunnel.Id
} finally {
    if (-not $tunnel.HasExited) { Stop-Process -Id $tunnel.Id -Force }
}
