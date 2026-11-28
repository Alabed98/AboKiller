<#
.SYNOPSIS
    Erzeugt eine signierte Release-Vorbereitung (`update.json` + SHA-256) für GitHub Releases von AboCheck.

.EXAMPLE
    .\scripts\prepare-release.ps1 `
        -ApkPath "app\build\outputs\apk\release\app-release.apk" `
        -VersionCode 2 `
        -VersionName "1.1.0" `
        -ReleaseNotes "- Neuer Statistik-Tab`n- Kleinere Verbesserungen"
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$ApkPath,

    [Parameter(Mandatory = $true)]
    [int]$VersionCode,

    [Parameter(Mandatory = $true)]
    [string]$VersionName,

    [Parameter(Mandatory = $false)]
    [string]$Tag,

    [Parameter(Mandatory = $false)]
    [string]$ReleaseNotes = "Verbesserungen und Fehlerbehebungen.",

    [Parameter(Mandatory = $false)]
    [string]$RepoOwner = "Alabed98",

    [Parameter(Mandatory = $false)]
    [string]$RepoName = "AboKiller",

    [Parameter(Mandatory = $false)]
    [string]$OutputDir = "release-output"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "APK nicht gefunden: $ApkPath"
}

if ($VersionCode -le 0) {
    throw "VersionCode muss größer als 0 sein."
}

$VersionName = $VersionName.Trim()
if ([string]::IsNullOrWhiteSpace($VersionName)) {
    throw "VersionName darf nicht leer sein."
}

$Tag = if ([string]::IsNullOrWhiteSpace($Tag)) { "v$VersionName" } else { $Tag.Trim() }

New-Item -ItemType Directory -Path $OutputDir -Force | Out-Null

$targetApkName = "AboCheck-$VersionName.apk"
$targetApkPath = Join-Path $OutputDir $targetApkName
Copy-Item -LiteralPath $ApkPath -Destination $targetApkPath -Force

$sha256 = (Get-FileHash -LiteralPath $targetApkPath -Algorithm SHA256).Hash.ToLowerInvariant()
$apkUrl = "https://github.com/$RepoOwner/$RepoName/releases/download/$Tag/$targetApkName"

$manifest = [ordered]@{
    versionCode  = $VersionCode
    versionName  = $VersionName
    apkUrl       = $apkUrl
    sha256       = $sha256
    releaseNotes = $ReleaseNotes
}

$resolvedOutputDir = (Resolve-Path -LiteralPath $OutputDir).Path
$manifestPath = Join-Path $resolvedOutputDir "update.json"
$manifestJson = $manifest | ConvertTo-Json -Depth 4
[System.IO.File]::WriteAllText($manifestPath, $manifestJson, [System.Text.UTF8Encoding]::new($false))

Write-Host ""
Write-Host "Release-Dateien erfolgreich erstellt in: $OutputDir" -ForegroundColor Green
Write-Host "  1. APK:      $targetApkPath"
Write-Host "  2. Manifest: $(Join-Path $OutputDir 'update.json')"
Write-Host "  SHA-256:     $sha256"
Write-Host ""
Write-Host "Nächste Schritte auf GitHub (https://github.com/$RepoOwner/$RepoName/releases/new):" -ForegroundColor Cyan
Write-Host "  - Tag: $Tag"
Write-Host "  - Beide Dateien hochladen: $targetApkName UND update.json"
Write-Host "  - Release veröffentlichen (als 'Latest release')."
