# Startet sportClub lokal: prueft JDK, Docker und Frontend-Build, dann Spring Boot auf Port 27000.
# Aufruf:  .\start.cmd          (PostgreSQL ueber Docker, Daten bleiben erhalten)
#          .\start.cmd -H2      (ohne Docker, Daten nur im Speicher)
param([switch]$H2)

$ErrorActionPreference = 'Continue'  # native Tools schreiben Warnungen nach stderr; Exit-Codes werden selbst geprueft
Set-Location $PSScriptRoot

function Fail($message) {
    Write-Host "FEHLER: $message" -ForegroundColor Red
    exit 1
}

# 1. JDK 25
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
    $jdk = "$env:USERPROFILE\.jdks\openjdk-25.0.2"
    if (Test-Path "$jdk\bin\java.exe") { $env:JAVA_HOME = $jdk }
    else { Fail "JAVA_HOME zeigt auf kein JDK. Bitte JAVA_HOME auf ein JDK 25 setzen." }
}
Write-Host "JDK: $env:JAVA_HOME"

# 2. Docker (nur fuer PostgreSQL noetig)
if (-not $H2) {
    cmd /c "docker info >nul 2>&1"
    if ($LASTEXITCODE -ne 0) {
        $desktop = "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe"
        if (-not (Test-Path $desktop)) { Fail "Docker Desktop nicht gefunden. Installieren oder mit -H2 ohne Docker starten." }
        Write-Host "Docker Desktop wird gestartet ..."
        Start-Process $desktop
        $ready = $false
        for ($i = 0; $i -lt 60 -and -not $ready; $i++) {
            Start-Sleep -Seconds 3
            cmd /c "docker info >nul 2>&1"
            $ready = ($LASTEXITCODE -eq 0)
        }
        if (-not $ready) { Fail "Docker ist nach 3 Minuten nicht bereit. Docker Desktop pruefen oder mit -H2 starten." }
    }
    Write-Host "Docker: bereit"
}

# 3. Frontend bauen, falls noch nicht geschehen
if (-not (Test-Path "src\main\resources\static\index.html")) {
    if (-not (Get-Command npm -ErrorAction SilentlyContinue)) { Fail "Node.js/npm fehlt (wird fuer den Frontend-Build gebraucht)." }
    Write-Host "Frontend wird gebaut ..."
    Push-Location frontend
    try {
        if (-not (Test-Path node_modules)) { npm ci; if ($LASTEXITCODE -ne 0) { Fail "npm ci fehlgeschlagen" } }
        npm run build; if ($LASTEXITCODE -ne 0) { Fail "Frontend-Build fehlgeschlagen" }
    } finally { Pop-Location }
}

# 4. Port frei?
if (Get-NetTCPConnection -LocalPort 27000 -State Listen -ErrorAction SilentlyContinue) {
    Fail "Port 27000 ist schon belegt (laeuft die App bereits?)."
}

Write-Host "Starte sportClub auf http://localhost:27000 (Login admin/admin) ..." -ForegroundColor Green
if ($H2) { & .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2" }
else { & .\mvnw.cmd spring-boot:run }
