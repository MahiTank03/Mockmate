# Restores the newest backup (or the folder given with -Folder). This REPLACES the current database.
# Resume files are not touched.
param([string]$Folder = '')
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if ($Folder -eq '') {
  $latest = Get-ChildItem (Join-Path $root 'backups') -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
  if (-not $latest) { throw 'No backups found in the backups folder.' }
  $Folder = $latest.FullName
}
$dump = Join-Path $Folder 'mockmate.dump'
if (-not (Test-Path $dump)) { throw "No mockmate.dump found in $Folder" }

Write-Host "This will REPLACE the current database with: $dump"
if ((Read-Host 'Type YES to continue') -ne 'YES') { Write-Host 'Cancelled.'; return }

docker compose stop backend
docker compose cp $dump db:/tmp/restore.dump
docker compose exec -T db sh -c 'pg_restore -U $POSTGRES_USER -d $POSTGRES_DB --clean --if-exists --no-owner /tmp/restore.dump; rm -f /tmp/restore.dump'
docker compose start backend
Write-Host 'Restore finished. Wait a minute for the backend to start.'