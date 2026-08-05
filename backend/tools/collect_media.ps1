<#
.SYNOPSIS
  Download sample media (videos, shorts, images) for seeding the demo platform.

.DESCRIPTION
  Uses Invoke-WebRequest to fetch permissively-licensed sample video clips
  and picsum.photos images. Produces a CSV and JSON manifest in the output
  directory.

Usage example:
  powershell -ExecutionPolicy Bypass -File .\collect_media.ps1 -Videos 20 -Shorts 20 -Images 50 -Out '..\storage_seed'
#>

[CmdletBinding()]
param(
    [int]$Videos = 10,
    [int]$Shorts = 10,
    [int]$Images = 20,
    [string]$Out = "./storage_seed",
    [string]$Csv = "manifest.csv"
)

Set-StrictMode -Version Latest

$ErrorActionPreference = 'Stop'

$longVideoSources = @(
    'https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_1mb.mp4',
    'https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_5mb.mp4',
    'https://download.sample-videos.com/video123/mp4/720/big_buck_bunny_720p_10mb.mp4'
)

$shortVideoSources = @(
    'https://download.sample-videos.com/video123/mp4/240/big_buck_bunny_240p_1mb.mp4',
    'https://download.sample-videos.com/video123/mp4/240/big_buck_bunny_240p_2mb.mp4'
)

Function Ensure-Directory($Path) {
    if (-not (Test-Path $Path)) {
        New-Item -ItemType Directory -Path $Path | Out-Null
    }
}

Function Download-File($Url, $Destination) {
    Write-Host "Downloading $Url -> $Destination"
    try {
        Invoke-WebRequest -Uri $Url -OutFile $Destination -UseBasicParsing -TimeoutSec 60
        return @{ path = (Resolve-Path $Destination).Path; url = $Url; size = (Get-Item $Destination).Length }
    }
    catch {
        Write-Warning ([string]::Format('Failed to download {0}: {1}', $Url, $_))
        try {
            # create a small placeholder file so the seeder can reference a file path
            $bytes = [System.Text.Encoding]::UTF8.GetBytes('placeholder')
            [System.IO.File]::WriteAllBytes($Destination, $bytes)
            return @{ path = (Resolve-Path $Destination).Path; url = $Url; size = (Get-Item $Destination).Length }
        }
        catch {
            Write-Warning ([string]::Format('Failed to create placeholder for {0}: {1}', $Destination, $_))
            return $null
        }
    }
}

$outDir = Resolve-Path -LiteralPath $Out -ErrorAction SilentlyContinue
if (-not $outDir) { Ensure-Directory $Out; $outDir = Resolve-Path -LiteralPath $Out }
$outDir = $outDir.Path

$videosDir = Join-Path $outDir 'videos'
$shortsDir = Join-Path $outDir 'shorts'
$imagesDir = Join-Path $outDir 'images'
Ensure-Directory $videosDir; Ensure-Directory $shortsDir; Ensure-Directory $imagesDir

$manifest = @()

for ($i=0; $i -lt $Videos; $i++) {
    $src = $longVideoSources[$i % $longVideoSources.Count]
    $file = Join-Path $videosDir ("video_{0:000}.mp4" -f ($i+1))
    $info = Download-File -Url $src -Destination $file
    if ($info) { $manifest += @{ kind='video'; file=$info.path; url=$info.url; size=$info.size } }
}

for ($i=0; $i -lt $Shorts; $i++) {
    $src = $shortVideoSources[$i % $shortVideoSources.Count]
    $file = Join-Path $shortsDir ("short_{0:000}.mp4" -f ($i+1))
    $info = Download-File -Url $src -Destination $file
    if ($info) { $manifest += @{ kind='short'; file=$info.path; url=$info.url; size=$info.size } }
}

for ($i=0; $i -lt $Images; $i++) {
    $seed = $i + 1
    $src = "https://picsum.photos/seed/$seed/1280/720"
    $file = Join-Path $imagesDir ("image_{0:000}.jpg" -f ($i+1))
    $info = Download-File -Url $src -Destination $file
    if ($info) { $manifest += @{ kind='image'; file=$info.path; url=$info.url; size=$info.size } }
}

$csvPath = Join-Path $outDir $Csv
$jsonPath = Join-Path $outDir 'manifest.json'

[System.IO.File]::WriteAllText($jsonPath, ($manifest | ConvertTo-Json -Depth 4))

$rows = $manifest | ForEach-Object { [PSCustomObject]@{ kind=$_.kind; file=$_.file; url=$_.url; size=$_.size } }
$rows | Export-Csv -Path $csvPath -NoTypeInformation -Force

Write-Host "Done. Files saved under $outDir. Manifest: $csvPath, $jsonPath"
