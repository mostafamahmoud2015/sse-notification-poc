#Requires -Version 5.1
<#
.SYNOPSIS
    Starts the SSE backend (8099) and gateway (8081).
    Ctrl+C cleanly stops both processes and waits for ports to be released.
#>
$ErrorActionPreference = 'Stop'
$ROOT = $PSScriptRoot

# ── helpers ────────────────────────────────────────────────────────────────────
function Die([string]$msg) { Write-Host "[ERROR] $msg" -ForegroundColor Red; exit 1 }
function Info([string]$msg) { Write-Host $msg -ForegroundColor Cyan }

function Kill-Tree([int]$pid) {
    if ($pid -le 4) { return }
    $children = Get-WmiObject Win32_Process -Filter "ParentProcessId=$pid" -ErrorAction SilentlyContinue
    foreach ($c in $children) { Kill-Tree $c.ProcessId }
    Stop-Process -Id $pid -Force -ErrorAction SilentlyContinue
    & taskkill.exe /F /T /PID $pid 2>&1 | Out-Null
}

function Wait-Port([int]$port, [int]$timeoutSec = 180) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        $tcp = $null
        try {
            $tcp = [System.Net.Sockets.TcpClient]::new()
            $tcp.Connect('127.0.0.1', $port)
            $tcp.Close()
            return $true
        } catch {
            Start-Sleep -Milliseconds 400
        } finally {
            if ($tcp) { $tcp.Dispose() }
        }
    }
    return $false
}

function Wait-PortFree([int]$port, [int]$timeoutSec = 20) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        $tcp = $null
        try {
            $tcp = [System.Net.Sockets.TcpClient]::new()
            $tcp.Connect('127.0.0.1', $port)
            $tcp.Close()
            Start-Sleep -Milliseconds 300
        } catch {
            return
        } finally {
            if ($tcp) { $tcp.Dispose() }
        }
    }
}

# ── validate workspace ─────────────────────────────────────────────────────────
if (-not (Test-Path "$ROOT\backend\pom.xml"))  { Die "backend\pom.xml not found. Run from SSE project root." }
if (-not (Test-Path "$ROOT\gateway\pom.xml"))  { Die "gateway\pom.xml not found." }
if (-not (Test-Path "$ROOT\backend\mvnw.cmd")) { Die "backend\mvnw.cmd not found." }

# ── kill anything already on our ports ────────────────────────────────────────
Info "[0/6] Freeing ports 8081 and 8099..."
& "$ROOT\kill-sse-ports.ps1"
Write-Host ""

# ── Docker / Postgres ──────────────────────────────────────────────────────────
if (Test-Path "$ROOT\docker-compose.yml") {
    if ($env:SSE_SKIP_DOCKER -eq '1') {
        Info "[1/6] SSE_SKIP_DOCKER=1 -- skipping docker compose (PostgreSQL expected on localhost:5432)."
    } elseif (Get-Command docker -ErrorAction SilentlyContinue) {
        $ErrorActionPreference = 'Continue'
        docker info 2>&1 | Out-Null
        $dockerOk = ($LASTEXITCODE -eq 0)
        $ErrorActionPreference = 'Stop'
        if (-not $dockerOk) {
            Write-Host "[1/6] Docker Engine not running -- skipping compose. Start Docker Desktop or set SSE_SKIP_DOCKER=1." -ForegroundColor Yellow
        } else {
            Info "[1/6] Database: docker compose (PostgreSQL)..."
            $ErrorActionPreference = 'Continue'
            docker compose up -d 2>&1 | ForEach-Object { Write-Host $_ }
            $composeOk = ($LASTEXITCODE -eq 0)
            $ErrorActionPreference = 'Stop'
            if (-not $composeOk) { Write-Host "[WARN] docker compose failed -- expecting Postgres on :5432." -ForegroundColor Yellow }
        }
    } else {
        Write-Host "[1/6] docker not on PATH -- need PostgreSQL on localhost:5432." -ForegroundColor Yellow
    }
} else {
    Write-Host "[1/6] No docker-compose.yml -- need PostgreSQL on localhost:5432." -ForegroundColor Yellow
}
Write-Host ""

Info "       Waiting for PostgreSQL on :5432..."
if (-not (Wait-Port 5432 120)) { Die "PostgreSQL not reachable on :5432 after 2 minutes." }
Write-Host ""

# ── Java check ────────────────────────────────────────────────────────────────
if (-not (Get-Command java -ErrorAction SilentlyContinue)) {
    if (-not $env:JAVA_HOME) { Die "Java not found. Install JDK 17+ and set JAVA_HOME." }
}
Info "[2/6] Java version:"
$ErrorActionPreference = 'Continue'
java -version 2>&1 | ForEach-Object { Write-Host $_ }
$ErrorActionPreference = 'Stop'
Write-Host ""

# ── Compile ───────────────────────────────────────────────────────────────────
Info "[3/6] Compiling backend and gateway (tests skipped)..."
$ErrorActionPreference = 'Continue'
& "$ROOT\backend\mvnw.cmd" -f "$ROOT\backend\pom.xml" -DskipTests compile 2>&1 | ForEach-Object { Write-Host $_ }
if ($LASTEXITCODE -ne 0) { $ErrorActionPreference = 'Stop'; Die "Backend compile failed." }
& "$ROOT\backend\mvnw.cmd" -f "$ROOT\gateway\pom.xml" -DskipTests compile 2>&1 | ForEach-Object { Write-Host $_ }
$ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { Die "Gateway compile failed." }
Write-Host ""

# ── Launch helper: write a no-space temp .cmd so paths with spaces never break ─
function Start-SpringBoot([string]$pom) {
    # Temp file has no spaces (e.g. C:\Users\...\AppData\Local\Temp\sse_abc123.cmd)
    $bat = [System.IO.Path]::Combine(
        [System.IO.Path]::GetTempPath(),
        "sse_" + [System.IO.Path]::GetRandomFileName().Replace('.','') + ".cmd"
    )
    $content = "@echo off`r`ncall `"$ROOT\backend\mvnw.cmd`" -f `"$pom`" spring-boot:run`r`n"
    [System.IO.File]::WriteAllText($bat, $content, [System.Text.Encoding]::ASCII)
    return Start-Process -FilePath "cmd.exe" -ArgumentList "/c `"$bat`"" `
        -WorkingDirectory $ROOT -PassThru -NoNewWindow
}

# ── Start backend ──────────────────────────────────────────────────────────────
Info "[4/6] Starting backend on :8099 (background)..."
$beProc = Start-SpringBoot "$ROOT\backend\pom.xml"

Info "      Waiting for backend on :8099 (up to 3 min on first run)..."
if (-not (Wait-Port 8099 180)) {
    Kill-Tree $beProc.Id
    Die "Backend never came up on :8099."
}
Write-Host ""

# ── Start gateway and wait (foreground) ───────────────────────────────────────
Info "[5/6] API Gateway on :8081 --> backend :8099"
Info "[6/6] Press Ctrl+C to stop both gateway and backend."
Write-Host ""

$gwProc = Start-SpringBoot "$ROOT\gateway\pom.xml"

try {
    # Block here; Ctrl+C raises a termination exception caught by finally.
    $gwProc.WaitForExit()
} finally {
    Write-Host ""
    Write-Host "[be.ps1] Shutting down -- killing gateway and backend..." -ForegroundColor Yellow
    Kill-Tree $gwProc.Id
    Kill-Tree $beProc.Id
    Write-Host "[be.ps1] Waiting for ports 8081 and 8099 to be released..."
    Wait-PortFree 8081
    Wait-PortFree 8099
    Write-Host "[be.ps1] Done. Both ports are free." -ForegroundColor Green
}
