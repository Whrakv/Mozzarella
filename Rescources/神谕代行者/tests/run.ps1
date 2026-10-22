param([Parameter(Mandatory = $true)][string]$JdkHome)
$ErrorActionPreference = 'Stop'
$rienRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..\..'))
$rienClasses = Join-Path $rienRoot 'build\rien-rule-tests'
New-Item -ItemType Directory -Force -Path $rienClasses | Out-Null
& (Join-Path $JdkHome 'bin\javac.exe') -encoding UTF-8 -d $rienClasses `
    (Join-Path $rienRoot 'src\main\java\com\mozzarella\role\rien\RienRules.java') `
    (Join-Path $rienRoot 'src\main\java\com\mozzarella\role\rien\RienRiftProfile.java') `
    (Join-Path $PSScriptRoot 'RienRulesTest.java') `
    (Join-Path $PSScriptRoot 'RienRiftProfileTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed. Use a Java 21 JDK.' }
& (Join-Path $JdkHome 'bin\java.exe') -cp $rienClasses com.mozzarella.role.rien.RienRulesTest
if ($LASTEXITCODE -ne 0) { throw 'Rien rule tests failed.' }
& (Join-Path $JdkHome 'bin\java.exe') -cp $rienClasses com.mozzarella.role.rien.RienRiftProfileTest
if ($LASTEXITCODE -ne 0) { throw 'Rien rift tests failed.' }
