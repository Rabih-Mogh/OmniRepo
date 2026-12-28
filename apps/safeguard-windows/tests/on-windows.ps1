# Installs Safeguard on the machine this runs on, tries what can only be tried on Windows,
# and removes it again, leaving it locked at the very end to see that the lock holds.
# It is meant for a machine that is thrown away afterwards (the Windows job in
# .github/workflows/safeguard-windows.yml). Don't run it on a PC you use: the last step
# locks Safeguard, and a locked Safeguard takes a day to unlock.
#
#   pwsh tests/on-windows.ps1 -Exe windows/bin/Release/Safeguard.exe
param([Parameter(Mandatory)][string]$Exe)

$ErrorActionPreference = 'Stop'
$Exe = (Resolve-Path $Exe).Path
$failed = 0

function Step($what) { Write-Host ""; Write-Host "== $what" }
function Expect($what, [bool]$holds) {
  if ($holds) { Write-Host "ok      $what" } else { Write-Host "FAILED  $what"; $script:failed++ }
}
# The program has no console of its own, so it is waited for and its exit code read.
function Safeguard([string[]]$arguments) {
  (Start-Process -FilePath $Exe -ArgumentList $arguments -Wait -PassThru).ExitCode
}
function Door { Get-Content 'C:\ProgramData\Safeguard\ui.json' -Raw | ConvertFrom-Json }
function Api($method, $what, $body) {
  $door = Door
  $arguments = @{ Method = $method; Uri = "http://127.0.0.1:$($door.port)/api/$what"; Headers = @{ 'X-Safeguard-Key' = $door.key }; TimeoutSec = 10 }
  if ($body) { $arguments.Body = ($body | ConvertTo-Json -Depth 6); $arguments.ContentType = 'application/json' }
  Invoke-RestMethod @arguments
}
function Until([scriptblock]$holds, $seconds = 30) {
  for ($i = 0; $i -lt $seconds; $i++) { if (& $holds) { return $true }; Start-Sleep 1 }
  return $false
}
function Addresses($name) {
  try { @(Resolve-DnsName $name -Type A -ErrorAction Stop | Where-Object { $_.IP4Address } | ForEach-Object { $_.IP4Address }) } catch { @() }
}
function DnsSettings { Get-DnsClientServerAddress | Sort-Object InterfaceIndex, AddressFamily | ForEach-Object { "$($_.InterfaceAlias)/$($_.AddressFamily): $($_.ServerAddresses -join ',')" } }

Step 'Before anything is installed'
$check = Join-Path $env:TEMP 'safeguard-check.txt'
$code = Safeguard @('check', $check)
Get-Content $check
Expect 'the check finds nothing that fails' ($code -eq 0)
$dnsBefore = DnsSettings
$hosts = "$env:SystemRoot\System32\drivers\etc\hosts"

Step 'Install'
Expect 'installing ends well' ((Safeguard @('install', '--quiet')) -eq 0)
Expect 'the service is running' ((Get-Service Safeguard -ErrorAction SilentlyContinue).Status -eq 'Running')
Expect 'the program is in Program Files' (Test-Path 'C:\Program Files\Safeguard\Safeguard.exe')
$state = Api Get state
Write-Host "version $($state.version), limits: $(($state.limits | ForEach-Object name) -join ', ')"
Expect 'a new install starts with the three limits and is not locked' ($state.limits.Count -eq 3 -and -not $state.locked)
$door = Door
Expect 'the pages are served' ((Invoke-WebRequest "http://127.0.0.1:$($door.port)/" -UseBasicParsing).StatusCode -eq 200)
$refused = $false
try { Invoke-RestMethod "http://127.0.0.1:$($door.port)/api/state" -TimeoutSec 10 | Out-Null } catch { $refused = $true }
Expect 'and answer nothing without the key' $refused

Step 'A blocked website'
Expect 'it is added at once' ((Api Post ask @{ change = @{ kind = 'add'; list = 'site'; value = 'blocked.example' } }).result -eq 'done')
Expect 'it is written into the hosts file' (Until { (Get-Content $hosts -Raw) -match '0\.0\.0\.0\s+www\.blocked\.example' } 20)
Expect 'and leads nowhere' (Until { (Addresses 'www.blocked.example') -contains '0.0.0.0' } 10)

Step 'Safe search'
Api Post ask @{ change = @{ kind = 'safe'; on = $true } } | Out-Null
$working = Until { (Api Get state).safeState.state -eq 'working' } 60
Write-Host "safe search: $((Api Get state).safeState | ConvertTo-Json -Compress)"
Expect 'it comes to work' $working
DnsSettings | ForEach-Object { Write-Host "  $_" }
Expect 'an adapter looks names up on this PC' ((DnsSettings) -match '127\.0\.0\.1')
Clear-DnsClientCache
$google = Addresses 'www.google.com'
Write-Host "www.google.com is at $($google -join ', ')"
Expect "Google is answered with its safe search address" ($google -contains '216.239.38.120')
Expect 'an ordinary website still resolves' ((Addresses 'www.wikipedia.org').Count -gt 0)
Expect 'a blocked website is still nowhere' ((Addresses 'sub.blocked.example') -contains '0.0.0.0')

Step 'What the watcher sees (shown, not judged: this machine may have no desktop to look at)'
try {
  $look = Join-Path $env:TEMP 'safeguard-look.txt'
  $edge = Start-Process 'msedge.exe' -ArgumentList '--no-first-run', 'https://example.com/' -PassThru -ErrorAction Stop
  Start-Sleep 6
  Safeguard @('look', '5', $look) | Out-Null
  Get-Content $look
  Write-Host "watching, as the service sees it: $((Api Get state).watching)"
  Stop-Process -Id $edge.Id -Force -ErrorAction SilentlyContinue
} catch { Write-Host "could not be tried: $_" }

Step 'Remove it while it is not locked'
Expect 'removing ends well' ((Safeguard @('uninstall', '--quiet')) -eq 0)
Expect 'the service is gone' (Until { -not (Get-Service Safeguard -ErrorAction SilentlyContinue) } 20)
Expect 'the hosts file is as it was' (-not ((Get-Content $hosts -Raw) -match 'Safeguard'))
$dnsAfter = DnsSettings
if (($dnsAfter -join '|') -ne ($dnsBefore -join '|')) { Write-Host "before:"; $dnsBefore; Write-Host "after:"; $dnsAfter }
Expect 'every adapter looks names up as it did before' (($dnsAfter -join '|') -eq ($dnsBefore -join '|'))
Expect 'names still resolve' ((Addresses 'www.wikipedia.org').Count -gt 0)
Expect 'what it kept is gone' (-not (Test-Path 'C:\ProgramData\Safeguard'))

Step 'Install again and lock it'
Start-Sleep 6
Expect 'installing again ends well' ((Safeguard @('install', '--quiet')) -eq 0)
Expect 'locking is immediate' ((Api Post ask @{ change = @{ kind = 'lock' } }).result -eq 'done')
Start-Sleep 15
& sc.exe stop Safeguard | Out-Host
Start-Sleep 3
Expect 'a locked service is still running after being told to stop' ((Get-Service Safeguard).Status -eq 'Running')
& sc.exe config Safeguard start= disabled | Out-Host
Expect 'and can not be switched off' ($LASTEXITCODE -ne 0)
Expect 'removing is refused' ((Safeguard @('uninstall', '--quiet')) -eq 2)
Expect 'and it is still there' ((Api Get state).locked)
$service = Get-CimInstance Win32_Service -Filter "Name='Safeguard'"
Stop-Process -Id $service.ProcessId -Force -ErrorAction SilentlyContinue
Expect 'ended by force, it is started again' (Until { (Get-Service Safeguard).Status -eq 'Running' -and (Get-CimInstance Win32_Service -Filter "Name='Safeguard'").ProcessId -ne $service.ProcessId } 30)
Expect 'and is still locked' (Until { try { (Api Get state).locked } catch { $false } } 20)

Write-Host ""
if ($failed -gt 0) { Write-Host "$failed failed."; exit 1 }
Write-Host 'Nothing failed.'
