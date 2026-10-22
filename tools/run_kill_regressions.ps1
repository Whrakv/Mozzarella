param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$project = Split-Path $PSScriptRoot -Parent
Push-Location -LiteralPath $project
try {
    $javac = if ($JavaHome) { Join-Path $JavaHome 'bin/javac.exe' } else { (Get-Command javac).Source }
    $java = if ($JavaHome) { Join-Path $JavaHome 'bin/java.exe' } else { (Get-Command java).Source }
    $output = Join-Path $project 'build/kill-regression-tests'
    New-Item -ItemType Directory -Path $output -Force | Out-Null
    $sources = @(
        'src/main/java/com/mozzarella/util/DeferredKillTracker.java',
        'src/main/java/com/mozzarella/util/KillRewardBatch.java',
        'src/main/java/com/mozzarella/role/SniperCompensationState.java',
        'src/main/java/com/mozzarella/role/rien/DeferredAttackContext.java',
        'src/main/java/com/mozzarella/role/rien/RienRules.java',
        'tools/tests/KillSettlementTest.java',
        'tools/tests/SniperCompensationStateTest.java',
        'tools/tests/RienDeferredAttackTest.java'
    )
    & $javac -encoding UTF-8 -d $output @sources
    if ($LASTEXITCODE -ne 0) { throw 'Regression compilation failed' }
    foreach ($test in @('KillSettlementTest', 'com.mozzarella.role.SniperCompensationStateTest',
            'com.mozzarella.role.rien.RienDeferredAttackTest')) {
        & $java -cp $output $test
        if ($LASTEXITCODE -ne 0) { throw "Regression failed: $test" }
    }
} finally { Pop-Location }
