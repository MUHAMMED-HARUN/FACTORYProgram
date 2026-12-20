# Builds Java layers in strict dependency order (same principle as Products):
#   SharedEntity  <-  DAL  <-  BAL  <-  API
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$out  = Join-Path $here 'out'

if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\javac.exe'))) {
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    $line = java -XshowSettings:properties -version 2>&1 | Select-String 'java.home' | Select-Object -First 1
    $ErrorActionPreference = $prevEap
    if (-not $line) { throw "Could not find JDK. Install JDK 21+ or set JAVA_HOME." }
    $env:JAVA_HOME = ($line.Line -split '=', 2)[1].Trim()
}
$javacExe = Join-Path $env:JAVA_HOME 'bin\javac.exe'
$jarExe   = Join-Path $env:JAVA_HOME 'bin\jar.exe'

function Build-Layer($name, $classpath) {
    $src  = Join-Path $here "$name\src"
    $dest = Join-Path $out $name
    if (Test-Path $dest) { Remove-Item -Recurse -Force $dest }
    New-Item -ItemType Directory -Force $dest | Out-Null
    $files = Get-ChildItem -Recurse -Filter *.java $src | ForEach-Object { $_.FullName }
    $javacArgs = @('-encoding', 'UTF-8', '--release', '21', '-d', $dest)
    if ($classpath) { $javacArgs += @('-cp', ($classpath -join ';')) }
    & $javacExe @javacArgs @files
    if ($LASTEXITCODE -ne 0) { throw "Build failed: $name" }
    Write-Host "OK  $name"
}

Build-Layer 'SharedEntity' $null
Build-Layer 'DAL' @("$out\SharedEntity")
Build-Layer 'BAL' @("$out\SharedEntity", "$out\DAL")
Build-Layer 'API' @("$out\SharedEntity", "$out\DAL", "$out\BAL")

$all = Join-Path $out 'all'
if (Test-Path $all) { Remove-Item -Recurse -Force $all }
New-Item -ItemType Directory -Force $all | Out-Null
foreach ($l in 'SharedEntity', 'DAL', 'BAL', 'API') { Copy-Item -Recurse -Force "$out\$l\*" $all }

$jarPath = Join-Path $out 'enventory-server.jar'
if (Test-Path $jarPath) {
    try { [IO.File]::Open($jarPath, 'Open', 'ReadWrite', 'None').Close() }
    catch { throw 'Server is still running (enventory-server.jar is locked). Stop it and build again.' }
}
& $jarExe --create --file $jarPath --main-class env.api.Main -C $all .
if ($LASTEXITCODE -ne 0) { throw 'jar creation failed' }
Write-Host "OK  $jarPath"
