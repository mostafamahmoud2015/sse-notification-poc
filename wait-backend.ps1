# Waits until something accepts TCP connections on the backend port (default 8099).
param(
    [int] $Port = 8099,
    [int] $TimeoutSec = 180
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
        Write-Host "[be.cmd] Backend is accepting connections on port $Port (after ${secs}s)."
        exit 0
    }
    catch {
        if ($null -ne $client) { $client.Dispose() }
        Start-Sleep -Milliseconds 500
        $n++
        if ($n % 30 -eq 0) {
            $elapsed = [int]((Get-Date) - $start).TotalSeconds
            Write-Host "[be.cmd] Still waiting for backend on :$Port ... (${elapsed}s / ${TimeoutSec}s)"
        }
    }
}
Write-Host "[be.cmd] ERROR: Nothing is listening on port $Port after ${TimeoutSec}s."
Write-Host "        Fix the error in the Maven/Spring output above (DB, Flyway, port conflict), then run be.cmd again."
exit 1
