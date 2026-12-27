<#
.SYNOPSIS
    Compresses daily client builds and rolls them up monthly.

.DESCRIPTION
    Daily (run any day): zips yesterday's build folders
        Ryause-Build\<MMddyy>\          -> Ryause-Build\archive\<MMddyy>.zip
        Beta-builds\<MMddyy>\           -> Beta-builds\archive\<MMddyy>.zip
    and removes the original folders.

    On the 1st of a month: additionally rolls up last month's daily zips into
        Ryause-Build\archive\<yyyy-MM>-release.zip
        Beta-builds\archive\<yyyy-MM>-beta.zip
    and removes those daily zips.

    Folder dates are parsed from their <MMddyy> names (the client's build
    output naming). Idempotent: already-archived folders/zips are skipped.
    Run it manually any time, or install the daily Scheduled Task with
    -InstallTask / -UninstallTask.

.PARAMETER RootDir
    Workspace root containing Ryause-Build and Beta-builds.
    Default: the folder this script lives in.

.PARAMETER Date
    "Today" for the schedule math (default: actual today). Use to test
    month-boundary behaviour, e.g. -Date 2027-01-01.

.PARAMETER DryRun
    Print what would happen without touching anything.

.EXAMPLE
    .\Compress-Builds.ps1
    .\Compress-Builds.ps1 -DryRun
    .\Compress-Builds.ps1 -Date 2027-01-01 -DryRun
    .\Compress-Builds.ps1 -InstallTask
#>
[CmdletBinding()]
param(
    [string]$RootDir = '',
    [datetime]$Date = [datetime]::Today,
    [switch]$DryRun,
    [switch]$InstallTask,
    [switch]$UninstallTask
)

# $PSScriptRoot as a parameter default is empty in some invocation modes (PS 5.1 -File).
if (-not $RootDir) { $RootDir = if ($PSScriptRoot) { $PSScriptRoot } else { (Get-Location).Path } }

$ErrorActionPreference = 'Stop'
$TaskName = 'Ryause Compress Builds'

function Write-Log([string]$Msg) { Write-Host "[Compress-Builds] $Msg" }

function Test-BuildDate([string]$Name, [datetime]$Expected) {
    $parsed = $null
    if ([datetime]::TryParseExact($Name, 'MMddyy', [Globalization.CultureInfo]::InvariantCulture,
            [Globalization.DateTimeStyles]::None, [ref]$parsed)) {
        return $parsed.Date -eq $Expected.Date
    }
    return $false
}

function Compress-Folder([string]$Source, [string]$ZipPath) {
    if ($DryRun) {
        Write-Log "[dry-run] zip $Source -> $ZipPath"
        return
    }
    $parent = Split-Path -Parent $ZipPath
    if (-not (Test-Path $parent)) { New-Item -ItemType Directory -Force $parent | Out-Null }
    if (Test-Path $ZipPath) {
        Write-Log "Archive exists, removing source folder anyway: $ZipPath"
    } else {
        Compress-Archive -Path "$Source\*" -DestinationPath $ZipPath -CompressionLevel Optimal
        Write-Log "Created $ZipPath"
    }
    Remove-Item $Source -Recurse -Force
    Write-Log "Removed $Source"
}

function Compress-Daily([datetime]$Day) {
    $folderName = $Day.ToString('MMddyy')
    foreach ($channel in @('Ryause-Build', 'Beta-builds')) {
        $src = Join-Path $RootDir (Join-Path $channel $folderName)
        if (Test-Path $src) {
            Compress-Folder $src (Join-Path $RootDir (Join-Path $channel (Join-Path 'archive' "$folderName.zip")))
        }
    }
}

function Rollup-Month([datetime]$FirstOfMonth) {
    $prev = $FirstOfMonth.AddMonths(-1)
    $stamp = $prev.ToString('yyyy-MM')
    foreach ($pair in @(
        @{ Dir = 'Ryause-Build'; Suffix = 'release' },
        @{ Dir = 'Beta-builds';  Suffix = 'beta' }
    )) {
        $archive = Join-Path $RootDir (Join-Path $pair.Dir 'archive')
        if (-not (Test-Path $archive)) { continue }
        $daily = Get-ChildItem $archive -Filter '*.zip' -File | Where-Object {
            if ($_.BaseName -notmatch '^\d{6}$') { return $false }
            $d = [datetime]::MinValue
            [datetime]::TryParseExact($_.BaseName, 'MMddyy', [Globalization.CultureInfo]::InvariantCulture, [Globalization.DateTimeStyles]::None, [ref]$d) -and
                $d.Year -eq $prev.Year -and $d.Month -eq $prev.Month
        }
        if (-not $daily) { continue }

        $monthly = Join-Path $archive "$stamp-$($pair.Suffix).zip"
        if (Test-Path $monthly) {
            Write-Log "Monthly archive exists, removing daily zips: $monthly"
        } elseif ($DryRun) {
            Write-Log "[dry-run] monthly rollup $($pair.Dir): $($daily.Count) daily zip(s) -> $monthly"
        } else {
            $tmp = Join-Path $archive ($stamp + '-' + $pair.Suffix + '-tmp')
            New-Item -ItemType Directory -Force $tmp | Out-Null
            foreach ($zip in $daily) {
                Expand-Archive -Path $zip.FullName -DestinationPath (Join-Path $tmp $zip.BaseName) -Force
            }
            Compress-Archive -Path "$tmp\*" -DestinationPath $monthly -CompressionLevel Optimal
            Remove-Item $tmp -Recurse -Force
            Write-Log "Created $monthly from $($daily.Count) daily zip(s)"
        }
        if (-not $DryRun) {
            foreach ($zip in $daily) { Remove-Item $zip.FullName -Force }
            Write-Log "Removed $($daily.Count) daily zip(s) from $archive"
        }
    }
}

if ($UninstallTask) {
    if (Get-ScheduledTask -TaskName $TaskName -ErrorAction SilentlyContinue) {
        Unregister-ScheduledTask -TaskName $TaskName -Confirm:$false
        Write-Log "Scheduled task '$TaskName' removed."
    } else {
        Write-Log "Scheduled task '$TaskName' not present."
    }
    return
}

if ($InstallTask) {
    $action = New-ScheduledTaskAction -Execute 'powershell.exe' `
        -Argument "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$PSCommandPath`""
    $trigger = New-ScheduledTaskTrigger -Daily -At '00:05'
    $settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -RestartCount 3 -RestartInterval (New-TimeSpan -Minutes 5)
    Register-ScheduledTask -TaskName $TaskName -Action $action -Trigger $trigger -Settings $settings `
        -Description 'Zip yesterday builds; on the 1st roll up last month. See Compress-Builds.ps1.' -Force | Out-Null
    Write-Log "Installed daily scheduled task '$TaskName' (00:05). Run now with: .\$([IO.Path]::GetFileName($PSCommandPath))"
    return
}

$yesterday = $Date.AddDays(-1)
Write-Log "Root: $RootDir | today: $($Date.ToString('yyyy-MM-dd')) | archiving: $($yesterday.ToString('yyyy-MM-dd'))"
Compress-Daily $yesterday

if ($Date.Day -eq 1) {
    Write-Log "First of month: rolling up $($Date.AddMonths(-1).ToString('yyyy-MM'))."
    Rollup-Month $Date
}
Write-Log 'Done.'
