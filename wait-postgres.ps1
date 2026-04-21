# Waits until PostgreSQL accepts TCP on port 5432 (Docker or local install).
param(
    [int] $Port = 5432,
    [int] $TimeoutSec = 120
)
$ErrorActionPreference = 'SilentlyContinue'
$deadline = (Get-Date).AddSeconds($TimeoutSec)
$start = Get-Date
$n = 0
while ((Get-Date) -lt $deadline) {
    $client = $null
    try {
        $client = New-Object System.Net.Sockets.TcpClient
        $client.Connect('127.0.0.1', $Port)
        $client.Close()
        $secs = [int]((Get-Date) - $start).TotalSeconds
        Write-Host "[be.cmd] PostgreSQL is accepting connections on port $Port (after ${secs}s)."
        exit 0
    }
    catch {
        if ($null -ne $client) { $client.Dispose() }
        Start-Sleep -Milliseconds 500
        $n++
        if ($n % 30 -eq 0) {
            $elapsed = [int]((Get-Date) - $start).TotalSeconds
            Write-Host "[be.cmd] Still waiting for PostgreSQL on :$Port ... (${elapsed}s / ${TimeoutSec}s)"
        }
    }
}
Write-Host "[be.cmd] ERROR: Nothing is listening on port $Port after ${TimeoutSec}s."
Write-Host "        Docker: start Docker Desktop, then: docker compose up -d  (or run db.cmd)"
Write-Host "        Local: install PostgreSQL, create DB/user app (see application.yml)."
Write-Host "        If you use only local Postgres: set SSE_SKIP_DOCKER=1 before be.cmd to skip Docker."
exit 1
