# Backs up the database and the resume files into backups\<date-time>.
# The backups folder holds real student data. It is git-ignored. Never share it.
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$stamp = Get-Date -Format 'yyyyMMdd-HHmm'
$dir = Join-Path $root "backups\$stamp"
New-Item -ItemType Directory -Force -Path $dir | Out-Null

docker compose exec -T db sh -c 'pg_dump -U $POSTGRES_USER -d $POSTGRES_DB -Fc -f /tmp/mockmate.dump'
if ($LASTEXITCODE -ne 0) { throw 'Database dump failed. Is Docker running and the db container up?' }

docker compose cp db:/tmp/mockmate.dump (Join-Path $dir 'mockmate.dump')
if ($LASTEXITCODE -ne 0) { throw 'Could not copy the dump out of the container.' }
docker compose exec -T db sh -c 'rm -f /tmp/mockmate.dump'

docker compose cp backend:/data/resumes (Join-Path $dir 'resumes')
if ($LASTEXITCODE -ne 0) { Write-Host 'No resume files were copied (there may be none yet).' }

Write-Host "Backup saved in $dir"
Get-ChildItem $dir -Recurse -File | Measure-Object -Property Length -Sum |
  ForEach-Object { '{0} files, {1:N0} bytes' -f $_.Count, $_.Sum }