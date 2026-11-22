$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ComposePath = Join-Path $ProjectRoot "backend\docker-compose.yml"

Set-Location $ProjectRoot
& docker compose --env-file .env -f $ComposePath down --remove-orphans
Write-Host "Stopped. Database volume is preserved."
