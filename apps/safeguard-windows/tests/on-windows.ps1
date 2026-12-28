# Installs Safeguard on the machine this runs on, tries what can only be tried on Windows,
# and removes it again, leaving it locked at the very end to see that the lock holds.
# It is meant for a machine that is thrown away afterwards (the Windows job in
# .github/workflows/safeguard-windows.yml). Don't run it on a PC you use: the last step
# locks Safeguard, and a locked Safeguard takes a day to unlock.
#
#   pwsh tests/on-windows.ps1 -Exe windows/bin/Release/Safeguard.exe
#
# Everything it says is also left on the run as notes that anyone can read without
# signing in to GitHub: one for each thing that failed, and one with the whole of it.
param([Parameter(Mandatory)][string]$Exe)

$ErrorActionPreference = 'Stop'
$Exe = (Resolve-Path $Exe).Path
$failed = 0
$said = [System.Collections.Generic.List[string]]::new()

function Say($line) { Write-Host $line; $script:said.Add([string]$line) }
# A note on the run. Its text is one line as GitHub reads it, so line ends are written as codes.
function Note($kind, $title, $text) {
  $coded = ([string]$text).Replace('%', '%25').Replace("`r", '').Replace("`n", '%0A')
  Write-Host "::$kind title=$title::$coded"
}
function Finish($code) {
  Note 'notice' 'Safeguard on Windows: what was tried' ($script:said -join "`n")
  exit $code
}
# A step that breaks is written down and counted, and the script goes on with the next
# line, so that one run says as much as it can.
trap {
  Say "BROKE   $($_.Exception.Message)  ($($_.InvocationInfo.PositionMessage -replace '\s+', ' '))"
  Note 'error' 'Safeguard on Windows: broke' "$($_.Exception.Message)  (line $($_.InvocationInfo.ScriptLineNumber))"
  $script:failed++
  continue
}

function Step($what) { Say ''; Say "== $what" }
function Expect($what, $holds) {
  if ($holds) { Say "ok      $what" }
  else { Say "FAILED  $what"; Note 'error' 'Safeguard on Windows: failed' $what; $script:failed++ }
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
function Told($key, $name) { (Get-ItemProperty "HKLM:\SOFTWARE\Policies\$key" -ErrorAction SilentlyContinue).$name }
function Logs {
  foreach ($file in 'C:\ProgramData\Safeguard\service.log', "$env:TEMP\safeguard-install.log", "$env:TEMP\safeguard.log", "$env:SystemRoot\Temp\safeguard-service.log") {
    if (Test-Path $file) { Say "---- $file"; Get-Content $file -Tail 40 | ForEach-Object { Say "  $_" } }
  }
}

Step 'Before anything is installed'
$check = Join-Path $env:TEMP 'safeguard-check.txt'
$code = Safeguard @('check', $check)
if (Test-Path $check) { Get-Content $check | ForEach-Object { Say "  $_" } } else { Say '  (the check wrote nothing)' }
Expect 'the check finds nothing that fails' ($code -eq 0)
$dnsBefore = DnsSettings
$dnsBefore | ForEach-Object { Say "  $_" }
$hosts = "$env:SystemRoot\System32\drivers\etc\hosts"

Step 'Install'
$code = Safeguard @('install', '--quiet')
Expect "installing ends well (it ended with $code)" ($code -eq 0)
if ($code -ne 0) { Logs }
Expect 'the service is running' ((Get-Service Safeguard -ErrorAction SilentlyContinue).Status -eq 'Running')
Expect 'the program is in Program Files' (Test-Path 'C:\Program Files\Safeguard\Safeguard.exe')
$state = Api Get state
Say "version $($state.version)"
Expect 'a new install starts with the filter on, nothing blocked, and not locked' ($state.safe.on -and $state.lists.site.count -eq 0 -and -not $state.locked)
$door = Door
Expect 'the pages are served' ((Invoke-WebRequest "http://127.0.0.1:$($door.port)/" -UseBasicParsing).StatusCode -eq 200)
$refused = $false
try { Invoke-RestMethod "http://127.0.0.1:$($door.port)/api/state" -TimeoutSec 10 | Out-Null } catch { $refused = $true }
Expect 'and answer nothing without the key' $refused

Step 'The filter'
$working = Until { (Api Get state).safeState.state -eq 'working' } 60
Say "the filter: $((Api Get state).safeState | ConvertTo-Json -Compress)"
Expect 'it comes to work by itself' $working
DnsSettings | ForEach-Object { Say "  $_" }
Expect 'an adapter looks names up on this PC' (@(DnsSettings | Where-Object { $_ -match '127\.0\.0\.1' }).Count -gt 0)
Clear-DnsClientCache
$google = Addresses 'www.google.com'
Say "www.google.com is at $($google -join ', ')"
Expect 'Google is answered with its safe search address' ($google -contains '216.239.38.120')
Expect 'an adult website is refused' ((Addresses 'pornhub.com').Count -eq 0)
Expect 'an ordinary website still resolves' ((Addresses 'www.wikipedia.org').Count -gt 0)
Expect 'the name Firefox asks about first is answered as not there' ((Addresses 'use-application-dns.net').Count -eq 0)
Expect 'Chrome is told not to look names up its own way' ((Told 'Google\Chrome' 'DnsOverHttpsMode') -eq 'off')
Expect 'and Edge' ((Told 'Microsoft\Edge' 'DnsOverHttpsMode') -eq 'off')
Expect 'and Firefox' ((Told 'Mozilla\Firefox\DNSOverHTTPS' 'Enabled') -eq 0)

Step 'A blocked website'
Expect 'it is added at once' ((Api Post ask @{ change = @{ kind = 'add'; list = 'site'; value = 'blocked.example' } }).result -eq 'done')
Expect 'it is written into the hosts file' (Until { (Get-Content $hosts -Raw) -match '0\.0\.0\.0\s+www\.blocked\.example' } 20)
Expect 'and leads nowhere' (Until { (Addresses 'www.blocked.example') -contains '0.0.0.0' } 10)
Expect 'nor does anything under it' (Until { Clear-DnsClientCache; (Addresses 'sub.blocked.example') -contains '0.0.0.0' } 15)
Expect 'what a PC is not asked to keep is turned away' ((Api Post ask @{ change = @{ kind = 'add'; list = 'keyword'; value = 'casino' } }).result -eq 'invalid')
Expect 'switching the filter off waits' ((Api Post ask @{ change = @{ kind = 'safe'; on = $false } }).result -in 'queued', 'held')

Step 'Remove it while it is not locked'
$code = Safeguard @('uninstall', '--quiet')
Expect "removing ends well (it ended with $code)" ($code -eq 0)
Expect 'the service is gone' (Until { -not (Get-Service Safeguard -ErrorAction SilentlyContinue) } 20)
Expect 'the hosts file is as it was' (-not ((Get-Content $hosts -Raw) -match 'Safeguard'))
$dnsAfter = DnsSettings
if (($dnsAfter -join '|') -ne ($dnsBefore -join '|')) { Say 'after:'; $dnsAfter | ForEach-Object { Say "  $_" } }
Expect 'every adapter looks names up as it did before' (($dnsAfter -join '|') -eq ($dnsBefore -join '|'))
Expect 'the browsers are left as they were' ($null -eq (Told 'Google\Chrome' 'DnsOverHttpsMode') -and $null -eq (Told 'Mozilla\Firefox\DNSOverHTTPS' 'Enabled'))
Clear-DnsClientCache
Expect 'names still resolve' ((Addresses 'www.wikipedia.org').Count -gt 0)
Expect 'what it kept is gone' (-not (Test-Path 'C:\ProgramData\Safeguard'))

Step 'Install again and lock it'
Start-Sleep 6
$code = Safeguard @('install', '--quiet')
Expect "installing again ends well (it ended with $code)" ($code -eq 0)
Expect 'locking is immediate' ((Api Post ask @{ change = @{ kind = 'lock' } }).result -eq 'done')
Start-Sleep 15
& sc.exe stop Safeguard | Out-Null
Start-Sleep 3
Expect 'a locked service is still running after being told to stop' ((Get-Service Safeguard).Status -eq 'Running')
& sc.exe config Safeguard start= disabled | Out-Null
Expect 'and can not be switched off' ($LASTEXITCODE -ne 0)
Expect 'removing is refused' ((Safeguard @('uninstall', '--quiet')) -eq 2)
Expect 'and it is still there' ((Api Get state).locked)
$service = Get-CimInstance Win32_Service -Filter "Name='Safeguard'"
Stop-Process -Id $service.ProcessId -Force -ErrorAction SilentlyContinue
Expect 'ended by force, it is started again' (Until { (Get-Service Safeguard).Status -eq 'Running' -and (Get-CimInstance Win32_Service -Filter "Name='Safeguard'").ProcessId -ne $service.ProcessId } 30)
Expect 'and is still locked' (Until { try { (Api Get state).locked } catch { $false } } 20)

Step 'What it wrote down'
Logs

Say ''
if ($failed -gt 0) { Say "$failed failed."; Finish 1 }
Say 'Nothing failed.'
Finish 0
