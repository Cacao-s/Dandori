# 跑全部 Maestro 端對端測試（平板模擬器要先開好、App 已安裝）。從 Cacao 的同名腳本改寫。
# 用法：pwsh tools/scripts/e2e.ps1 [-AndroidTools D:\git\Android] [-Flow day]
# 截圖與報告放在 repo 根目錄的 .odin/tmp/e2e/（不進 git）
param(
    [string]$AndroidTools = 'D:\git\Android',
    [string]$Flow = ''
)

$ErrorActionPreference = 'Stop'
$root = Resolve-Path (Join-Path $PSScriptRoot '..\..')
$env:JAVA_HOME = Join-Path $AndroidTools 'jdk17'
$env:Path = (Join-Path $AndroidTools 'sdk\platform-tools') + ';' + $env:Path
$maestro = Join-Path $AndroidTools 'maestro-cli\maestro\bin\maestro.bat'
$out = Join-Path $root '.odin\tmp\e2e'
New-Item -ItemType Directory -Force $out | Out-Null

$flows = Get-ChildItem (Join-Path $root 'tools\e2e') -Filter '*.yaml' | Sort-Object Name
if ($Flow) { $flows = $flows | Where-Object { $_.BaseName -eq $Flow } }

& $maestro test @($flows.FullName) --no-ansi --test-output-dir $out
exit $LASTEXITCODE
