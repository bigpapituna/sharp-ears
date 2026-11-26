# Builds the APK the way releases ship (the debug build type, the coach compiled in, step clips, photos and voice packs from the
# public media host) with NO keys: no AI, email, PostHog or debug-route key reaches BuildConfig, so the APK can be handed out.
#
#   .\scripts\build-public.ps1                 # -> build\public\sharp-ears-<versionName>.apk, then the key and URL checks
#   .\scripts\build-public.ps1 -Out D:\x.apk   # copy the APK there instead
#
# app/build.gradle.kts reads every key from secrets.properties at the worktree root. This script refuses to run while that file
# exists, so a release can never pick keys up by accident. -AllowSecrets overrides that (the APK then carries whatever the file
# holds: only for a private build). The file is never read, printed or copied here, only tested for.
#
# MEDIA_BASE_URL is the public R2 host (CLAUDE.md "MEDIA_BASE_URL"); -Psharpears.mediabaseurl sits in defaultConfig, so it holds for
# every build type. VOICE_PACK_URL falls back to <MEDIA_BASE_URL>voices/. The checks after the build count key-shaped strings in
# classes*.dex (sk-or-v1-, xkeysib-, phc_), which must all be 0, look for the media URL, and print versionCode and versionName
# (aapt2). Exit 1 when a check fails.
#
# -PostHogOnly (2.38.1, Roy 2026-11-26): tester analytics on in a public build. secrets.properties may then hold only POSTHOG_KEY
# and POSTHOG_HOST (PostHog's project key is write-only, made to ship inside apps); any other name stops the build. Only the
# names are looked at, never the values. The checks then want phc_ present and the AI and email keys still 0.
param([string]$Out = "", [switch]$AllowSecrets, [switch]$PostHogOnly, [string]$Proxy = "", [string]$MediaBaseUrl = "https://pub-7518ad1cba3b4747815b445b25704d47.r2.dev/")

$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

$sp = Join-Path $root "secrets.properties"
if ($PostHogOnly) {
    if (-not (Test-Path $sp)) { Write-Error "-PostHogOnly needs secrets.properties with POSTHOG_KEY in $root."; exit 1 }
    $names = Get-Content $sp | Where-Object { $_ -match '^\s*[A-Za-z_]+\s*=' } | ForEach-Object { ($_ -split '=', 2)[0].Trim() }
    $other = $names | Where-Object { $_ -notin @("POSTHOG_KEY", "POSTHOG_HOST") }
    if ($other) { Write-Error ("secrets.properties holds more than PostHog: " + ($other -join ", ") + ". Remove those for a public build."); exit 1 }
    if ("POSTHOG_KEY" -notin $names) { Write-Error "secrets.properties has no POSTHOG_KEY."; exit 1 }
    $AllowSecrets = $true
}
if ((Test-Path $sp) -and -not $AllowSecrets) {
    Write-Error "secrets.properties is in $root. A public build must have no keys: move it out of the worktree (or pass -AllowSecrets for a private build)."
    exit 1
}
if (-not $MediaBaseUrl.EndsWith("/")) { $MediaBaseUrl += "/" }

# No local.properties in the worktrees: the SDK and the JDK from their usual places, unless already set.
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA "Android\Sdk" }
if (-not $env:JAVA_HOME -and (Test-Path "C:\Program Files\Android\Android Studio\jbr")) { $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr" }

# Quoted: PowerShell 5.1 splits an unquoted -Pa.b=c at the dot.
$ph = if ($PostHogOnly) { "-Psharpears.posthog=true" } else { "-Psharpears.posthog=false" }
$px = if ($Proxy) { "-Psharpears.proxy=$Proxy" } else { "-Psharpears.noproxy=1" }
& .\gradlew.bat assembleDebug "-Psharpears.afterdark=true" "-Psharpears.mediabaseurl=$MediaBaseUrl" $ph $px
if ($LASTEXITCODE) { exit $LASTEXITCODE }

$apk = Join-Path $root "app\build\outputs\apk\debug\app-debug.apk"
$aapt = Get-ChildItem (Join-Path $env:ANDROID_HOME "build-tools") -Directory | Sort-Object { [version]($_.Name -replace '[^0-9.].*$', '') } |
    Select-Object -Last 1 | ForEach-Object { Join-Path $_.FullName "aapt2.exe" }
$badging = (& $aapt dump badging $apk | Select-Object -First 1)
$code = if ($badging -match "versionCode='(\d+)'") { $Matches[1] } else { "?" }
$name = if ($badging -match "versionName='([^']+)'") { $Matches[1] } else { "unknown" }

# The checks: every classes*.dex as Latin-1 text (a byte for a char), so a key-shaped prefix is found wherever it sits.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($apk)
$latin = [System.Text.Encoding]::GetEncoding(28591)
$counts = [ordered]@{ "sk-or-v1-" = 0; "xkeysib-" = 0; "phc_" = 0 }
$url = 0
try {
    foreach ($e in $zip.Entries | Where-Object { $_.FullName -match '^classes\d*\.dex$' }) {
        $ms = New-Object System.IO.MemoryStream
        $s = $e.Open(); $s.CopyTo($ms); $s.Close()
        $text = $latin.GetString($ms.ToArray())
        foreach ($k in @($counts.Keys)) { $counts[$k] += ([regex]::Matches($text, [regex]::Escape($k))).Count }
        $url += ([regex]::Matches($text, [regex]::Escape($MediaBaseUrl))).Count
    }
} finally { $zip.Dispose() }

$bad = $false
foreach ($k in $counts.Keys) {
    Write-Host ("key check  {0,-10} {1}" -f $k, $counts[$k])
    if ($PostHogOnly -and $k -eq "phc_") { if ($counts[$k] -eq 0) { $bad = $true } } elseif ($counts[$k] -ne 0) { $bad = $true }
}
Write-Host ("media URL  {0} ({1} in dex)" -f $(if ($url -gt 0) { "present" } else { "MISSING" }), $url)
if ($url -eq 0) { $bad = $true }
Write-Host "version    $name ($code)"

if (-not $Out) { $Out = Join-Path $root "build\public\sharp-ears-$name.apk" }
New-Item -ItemType Directory -Force (Split-Path $Out -Parent) | Out-Null
Copy-Item $apk $Out -Force
Write-Host ("APK        {0} ({1:N0} bytes)" -f $Out, (Get-Item $Out).Length)
if ($bad) { Write-Error "a check failed: do not ship this APK"; exit 1 }
