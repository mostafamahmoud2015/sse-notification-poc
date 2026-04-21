# Frees ports used by this project's gateway (8081) and backend (8099).
# Does NOT touch 5432 (PostgreSQL) or 8080 (Docker Desktop owns it permanently).
# After killing, waits until every port is actually released by the OS before returning.
param(
    [int[]] $Ports = @(8081, 8099),
    [int] $MaxKillAttempts = 3,
    [int] $WaitPortFreeTimeoutSec = 20
)
$ErrorActionPreference = 'SilentlyContinue'

function Get-ListenerPids([int[]] $PortList) {
    $set = [System.Collections.Generic.HashSet[int]]::new()
    foreach ($port in $PortList) {
        Get-NetTCPConnection -LocalPort $port -ErrorAction SilentlyContinue | ForEach-Object {
            if ($_.State -eq 'Listen') { [void]$set.Add($_.OwningProcess) }
        }
    }
    foreach ($line in (netstat -ano)) {
        if ($line -notmatch 'LISTEN') { continue }
        if ($line -notmatch '\s+(\d+)\s*$') { continue }
        $procId = [int]$Matches[1]
        if ($procId -le 4) { continue }
        foreach ($port in $PortList) {
            $p = [regex]::Escape([string]$port)
            if ($line -match (":$p" + '\s+')) { [void]$set.Add($procId); break }
        }
    }
    return $set
}

function Stop-OnePid([int] $id) {
    if ($id -le 4) { return }
    $proc = Get-Process -Id $id -ErrorAction SilentlyContinue
    $name = if ($proc) { $proc.ProcessName } else { '?' }
    Write-Host "[kill] Stopping PID $id ($name)"
    Stop-Process -Id $id -Force -ErrorAction SilentlyContinue
    & taskkill.exe /F /T /PID $id 2>&1 | Out-Null
}

function Test-PortFree([int] $port) {
    $tcp = $null
    try {
        $tcp = [System.Net.Sockets.TcpClient]::new()
        $tcp.Connect('127.0.0.1', $port)
        $tcp.Close()
        return $false
    } catch {
        return $true
    } finally {
        if ($tcp) { $tcp.Dispose() }
    }
}

function Wait-PortFree([int] $port, [int] $timeoutSec) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-PortFree $port) { return $true }
        Start-Sleep -Milliseconds 300
    }
    return $false
}

for ($attempt = 1; $attempt -le $MaxKillAttempts; $attempt++) {
    $pids = Get-ListenerPids $Ports
    if ($pids.Count -eq 0) { break }
    Write-Host "[kill] Attempt $attempt -- found $($pids.Count) process(es) on ports $($Ports -join ',')."
    foreach ($id in $pids) { Stop-OnePid $id }
    Start-Sleep -Milliseconds 600
}

foreach ($port in $Ports) {
    if (Test-PortFree $port) { continue }
    Write-Host "[kill] Waiting up to ${WaitPortFreeTimeoutSec}s for port $port to be released..."
    $freed = Wait-PortFree $port $WaitPortFreeTimeoutSec
    if ($freed) {
        Write-Host "[kill] Port $port is now free."
    } else {
        Write-Host "[kill] WARNING: Port $port still in use after ${WaitPortFreeTimeoutSec}s -- Spring may fail to bind."
    }
}
