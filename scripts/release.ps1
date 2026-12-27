param(
    [Parameter(Mandatory = $false)]
    [string]$VersionName = "",
    [Parameter(Mandatory = $false)]
    [string]$Changelog = "常规优化与问题修复",
    [Parameter(Mandatory = $false)]
    [switch]$SkipBump
)

$ErrorActionPreference = "Stop"

if (Get-Command python -ErrorAction SilentlyContinue) {
    python scripts\check_invariants.py
    if ($LASTEXITCODE -ne 0) { throw "Repository invariant checks failed." }
}

$buildFile = "app\build.gradle.kts"
$content = Get-Content $buildFile -Raw

if (-not $SkipBump) {
    if ($content -match "versionCode = (\d+)") {
        $oldCode = [int]$matches[1]
    } else {
        throw "Could not find versionCode in $buildFile"
    }

    if ($VersionName -ne "") {
        $targetVersionName = $VersionName
    } elseif ($content -match 'versionName = "(\d+)\.(\d+)\.(\d+)"') {
        $maj = [int]$matches[1]
        $min = [int]$matches[2]
        $pat = [int]$matches[3] + 1
        $targetVersionName = "$maj.$min.$pat"
    } else {
        throw "Could not parse versionName in $buildFile"
    }

    # Prevent colliding with an existing GitHub Release tag (e.g. past v1.7.0 collision)
    if (Get-Command gh -ErrorAction SilentlyContinue) {
        $existingTag = gh release view "v$targetVersionName" --repo deng98732/ShanKuaiIME --json tagName --jq ".tagName" 2>$null
        if ($LASTEXITCODE -eq 0 -and $existingTag -eq "v$targetVersionName") {
            throw "GitHub Release tag 'v$targetVersionName' already exists. Pass a higher -VersionName (check: gh release list --repo deng98732/ShanKuaiIME)."
        }
        $remoteCode = gh api repos/deng98732/ShanKuaiIME/contents/version.json --jq ".content" 2>$null
        if ($LASTEXITCODE -eq 0 -and $remoteCode) {
            try {
                $decoded = [System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String(($remoteCode -replace "\s", "")))
                $remoteObj = $decoded | ConvertFrom-Json
                if ($remoteObj.versionCode -and [int]$remoteObj.versionCode -gt $oldCode) {
                    $oldCode = [int]$remoteObj.versionCode
                }
            } catch {}
        }
    }

    $newCode = $oldCode + 1
    $VersionName = $targetVersionName
    $content = [regex]::Replace($content, 'versionCode = \d+', "versionCode = $newCode", 1)
    $content = [regex]::Replace($content, 'versionName = "[^"]+"', "versionName = `"$VersionName`"", 1)

    Set-Content -Path $buildFile -Value $content -Encoding UTF8 -NoNewline
    Write-Host "Bumped version to v$VersionName (code $newCode)"
} else {
    if ($content -match "versionCode = (\d+)") { $newCode = [int]$matches[1] }
    if ($content -match 'versionName = "([^"]+)"') { $VersionName = $matches[1] }
    Write-Host "Building current version v$VersionName (code $newCode)"
}

$gradle = Get-ChildItem -Path "$env:USERPROFILE\.gradle\wrapper\dists" -Recurse -Filter "gradle.bat" |
    Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $gradle) { throw "Gradle binary not found in wrapper cache." }

& $gradle testDebugUnitTest assembleRelease --offline --console=plain
if ($LASTEXITCODE -ne 0) { throw "Gradle build/test failed." }

$apkSrc = "app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $apkSrc)) { throw "Signed release APK not found at $apkSrc" }

$apkDest = "ShanKuaiIME-v$VersionName-release.apk"
Copy-Item -Path $apkSrc -Destination $apkDest -Force
$sha = (Get-FileHash -Path $apkDest -Algorithm SHA256).Hash.ToLowerInvariant()

$updateCfg = Get-Content "app\src\main\java\com\shankuai\ime\updater\UpdateConfig.kt" -Raw
$repoBase = "https://github.com/YOUR_GITHUB_USER/YOUR_REPO"
if ($updateCfg -match 'const val VERSION_JSON_URL\s*=\s*"https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/') {
    $repoBase = "https://github.com/$($matches[1])/$($matches[2])"
}

$jsonObj = [ordered]@{
    versionCode = $newCode
    versionName = $VersionName
    downloadUrl = "$repoBase/releases/download/v$VersionName/$apkDest"
    changelog   = $Changelog
    sha256      = $sha
    forceUpdate = $false
}
$jsonObj | ConvertTo-Json | Set-Content -Path "version.json" -Encoding UTF8

if (Get-Command python -ErrorAction SilentlyContinue) {
    python scripts\check_invariants.py
    if ($LASTEXITCODE -ne 0) { throw "Post-release invariant checks failed." }
}

Write-Host ""
Write-Host "Release ready!"
Write-Host "  APK    : $apkDest"
Write-Host "  SHA256 : $sha"
Write-Host "  Next   : Upload $apkDest to GitHub Releases tag v$VersionName and commit version.json"
