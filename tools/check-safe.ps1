<#
.SYNOPSIS
    Run Ryause's real script safety scan (ScriptText.isSafe) on script files, offline.

.DESCRIPTION
    Compiles tools/SafeCheck.java against the actual ScriptText.java from the
    client sources (Ryause/src/main/java/omg/depchaivl/ryause/script/) plus the
    ScriptManager BLOCKED stub in tools/stubs/, then runs isSafe(source, false)
    on each given file. Mirrors the check ScriptManager.load() applies to
    unencrypted scripts (unless "Allow unsafe scripts" is on).

    JDK 8 is used when found (Temurin 8 under Program Files\Eclipse Adoptium,
    else %JAVA_HOME%, else javac on PATH).

.EXAMPLE
    .\tools\check-safe.ps1 ..\BowAimbot_decrypted.java
    .\tools\check-safe.ps1 script1.java script2.java

    Exit code 0 = all files safe, 1 = at least one blocked / error.
#>
param(
    [Parameter(Mandatory = $true, ValueFromRemainingArguments = $true)]
    [string[]]$Files
)

$ErrorActionPreference = 'Stop'

$toolsDir = $PSScriptRoot
$root = Split-Path $toolsDir -Parent
$scriptTextSrc = Join-Path $root 'Ryause\src\main\java\omg\depchaivl\ryause\script\ScriptText.java'
$stubSrc = Join-Path $toolsDir 'stubs\omg\depchaivl\ryause\script\ScriptManager.java'
$safeCheckSrc = Join-Path $toolsDir 'SafeCheck.java'

foreach ($f in @($scriptTextSrc, $stubSrc, $safeCheckSrc)) {
    if (-not (Test-Path $f)) { Write-Error "missing file: $f"; exit 1 }
}
foreach ($f in $Files) {
    if (-not (Test-Path $f)) { Write-Error "script file not found: $f"; exit 1 }
}

function Find-JdkTool([string]$name) {
    $temurin8 = "C:\Program Files\Eclipse Adoptium\jdk-8.0.514.1-hotspot\bin\$name.exe"
    if (Test-Path $temurin8) { return $temurin8 }
    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME "bin\$name.exe"
        if (Test-Path $candidate) { return $candidate }
    }
    $cmd = Get-Command $name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    return $null
}

$javac = Find-JdkTool 'javac'
$java = Find-JdkTool 'java'
if (-not $javac -or -not $java) { Write-Error "JDK 8 not found (looked in Eclipse Adoptium, %JAVA_HOME%, PATH)"; exit 1 }

$build = Join-Path $env:TEMP 'ryause-safe-check'
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
$pkgDir = Join-Path $build 'src\omg\depchaivl\ryause\script'
New-Item -ItemType Directory -Force $pkgDir | Out-Null
Copy-Item $scriptTextSrc (Join-Path $pkgDir 'ScriptText.java')
Copy-Item $stubSrc (Join-Path $pkgDir 'ScriptManager.java')
Copy-Item $safeCheckSrc (Join-Path $build 'src\SafeCheck.java')

try {
    $classesDir = Join-Path $build 'classes'
    New-Item -ItemType Directory -Force $classesDir | Out-Null
    & $javac -d $classesDir `
        (Join-Path $pkgDir 'ScriptText.java') `
        (Join-Path $pkgDir 'ScriptManager.java') `
        (Join-Path $build 'src\SafeCheck.java')
    if ($LASTEXITCODE -ne 0) { Write-Error "javac failed"; exit 1 }

    & $java -cp (Join-Path $build 'classes') SafeCheck @Files
    exit $LASTEXITCODE
} finally {
    Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
}
