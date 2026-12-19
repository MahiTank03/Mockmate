param([Parameter(Mandatory = $true)][ValidateSet('live', 'local')][string]$Mode)

$root = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $root '.env'
if (-not (Test-Path $envFile)) { throw 'No .env file found in the project folder.' }

if ($Mode -eq 'live') {
    # A terminal opened before Tailscale was installed does not know the command, so look in the usual folder too.
    $tailscale = (Get-Command tailscale -ErrorAction SilentlyContinue).Source
    if (-not $tailscale) { $tailscale = 'C:\Program Files\Tailscale\tailscale.exe' }
    if (-not (Test-Path $tailscale)) { throw 'Could not find Tailscale. Open a new PowerShell window (not VS Code) and try again.' }

    $dns = ((& $tailscale status --json | ConvertFrom-Json).Self.DNSName).TrimEnd('.')
    if (-not $dns) { throw 'Tailscale gave no machine name. Is Tailscale running and logged in?' }
    $values = [ordered]@{ ALLOWED_ORIGIN = "https://$dns"; COOKIE_SECURE = 'true' }
} else {
    $values = [ordered]@{ ALLOWED_ORIGIN = 'http://localhost:5173'; COOKIE_SECURE = 'false' }
}

$lines = [System.Collections.Generic.List[string]]::new([string[]][IO.File]::ReadAllLines($envFile))
foreach ($key in $values.Keys) {
    $found = $false
    for ($i = 0; $i -lt $lines.Count; $i++) {
        if ($lines[$i] -match "^$key=") { $lines[$i] = "$key=$($values[$key])"; $found = $true; break }
    }
    if (-not $found) { $lines.Add("$key=$($values[$key])") }
}
[IO.File]::WriteAllLines($envFile, $lines, (New-Object Text.UTF8Encoding($false)))

foreach ($key in $values.Keys) { "$key=$($values[$key])" }
'Done. Now run: docker compose up -d --build --force-recreate'