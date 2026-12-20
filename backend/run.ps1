param(
    [int]$Port = 8080
)
$ErrorActionPreference = 'Stop'
$jar = Join-Path $PSScriptRoot 'out\enventory-server.jar'
if (-not (Test-Path $jar)) { & (Join-Path $PSScriptRoot 'build.ps1') }
$root = Split-Path $PSScriptRoot -Parent
& java "-Dfile.encoding=UTF-8" -jar $jar $root $Port
