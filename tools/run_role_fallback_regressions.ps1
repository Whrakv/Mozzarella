param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
Push-Location -LiteralPath $project
try {
    $javac = if ($JavaHome) { Join-Path $JavaHome 'bin/javac.exe' } else { (Get-Command javac).Source }
    $java = if ($JavaHome) { Join-Path $JavaHome 'bin/java.exe' } else { (Get-Command java).Source }
    $output = Join-Path $project 'build/role-fallback-tests'
    New-Item -ItemType Directory -Path $output -Force | Out-Null
    & $javac -encoding UTF-8 -d $output 'src/main/java/com/mozzarella/util/RoleSlotFallback.java' 'tools/tests/RoleSlotFallbackTest.java'
    if ($LASTEXITCODE -ne 0) { throw 'Role fallback regression compilation failed' }
    & $java -cp $output RoleSlotFallbackTest
    if ($LASTEXITCODE -ne 0) { throw 'Role fallback regression failed' }
} finally { Pop-Location }
