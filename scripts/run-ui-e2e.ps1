$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $projectRoot 'backend'
$frontendDir = Join-Path $projectRoot 'frontend'
$mysql = if ($env:MYSQL_CLIENT) { $env:MYSQL_CLIENT } else { 'D:\mysql-9.5.0\mysql-9.5.0-winx64\bin\mysql.exe' }
$dbPassword = if ($env:TEST_DB_PASSWORD) { $env:TEST_DB_PASSWORD } else { '123456' }
$database = 'competition_system_ui_' + [Guid]::NewGuid().ToString('N')
$backendPort = 18081
$frontendPort = 5174
$tempRoot = Join-Path $env:TEMP $database
$uploadDir = Join-Path $tempRoot 'uploads'
$backendOut = Join-Path $tempRoot 'backend.log'
$backendErr = Join-Path $tempRoot 'backend.err.log'
$frontendOut = Join-Path $tempRoot 'frontend.log'
$frontendErr = Join-Path $tempRoot 'frontend.err.log'
$initSqlFile = Join-Path $tempRoot 'init.sql'
$backendProcess = $null
$frontendProcess = $null

function Stop-PortProcess([int]$port) {
    $listener = Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if ($listener) {
        Stop-Process -Id $listener.OwningProcess -Force -ErrorAction SilentlyContinue
    }
}

function Wait-Http([string]$uri, [int]$attempts = 60) {
    for ($i = 0; $i -lt $attempts; $i++) {
        try {
            Invoke-WebRequest -Uri $uri -UseBasicParsing -TimeoutSec 2 | Out-Null
            return
        } catch {
            if ($_.Exception.Response -and [int]$_.Exception.Response.StatusCode -eq 401) {
                return
            }
        }
        Start-Sleep -Milliseconds 500
    }
    throw "Timed out waiting for $uri"
}

try {
    New-Item -ItemType Directory -Force -Path $uploadDir | Out-Null

    $initSql = [IO.File]::ReadAllText((Join-Path $projectRoot 'sql\init.sql'))
    $initSql = $initSql.Replace('competition_system', $database)
    [IO.File]::WriteAllText($initSqlFile, $initSql, [Text.UTF8Encoding]::new($false))
    $mysqlProcess = Start-Process -FilePath $mysql `
        -ArgumentList @('-uroot', "--password=$dbPassword", '--default-character-set=utf8mb4') `
        -RedirectStandardInput $initSqlFile -WindowStyle Hidden -Wait -PassThru
    if ($mysqlProcess.ExitCode -ne 0) { throw 'Failed to initialize UI test database' }

    Push-Location $backendDir
    try {
        mvn -q package -DskipTests
        if ($LASTEXITCODE -ne 0) { throw 'Backend package failed' }
    } finally {
        Pop-Location
    }

    $env:DB_PASSWORD = $dbPassword
    $env:SPRING_DATASOURCE_URL = "jdbc:mysql://localhost:3306/$database" +
        '?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai' +
        '&allowPublicKeyRetrieval=true&useSSL=false'
    $env:SERVER_PORT = "$backendPort"
    $env:JWT_SECRET = 'ui-e2e-secret-key-at-least-32-characters-long'
    $env:CORS_ALLOWED_ORIGINS = "http://127.0.0.1:$frontendPort"
    $backendProcess = Start-Process -FilePath 'C:\Program Files\Java\jdk-17\bin\java.exe' `
        -ArgumentList '-jar',(Join-Path $backendDir 'target\competition-system-1.0.0.jar'),"--upload.dir=$uploadDir" `
        -RedirectStandardOutput $backendOut -RedirectStandardError $backendErr `
        -WindowStyle Hidden -PassThru

    Wait-Http "http://127.0.0.1:$backendPort/api/competition/list"

    $env:VITE_BACKEND_TARGET = "http://127.0.0.1:$backendPort"
    $env:UI_BASE_URL = "http://127.0.0.1:$frontendPort"
    $env:CI = '1'
    $frontendProcess = Start-Process -FilePath 'npm.cmd' `
        -ArgumentList 'run','dev','--','--host','127.0.0.1','--port',"$frontendPort",'--strictPort' `
        -WorkingDirectory $frontendDir `
        -RedirectStandardOutput $frontendOut -RedirectStandardError $frontendErr `
        -WindowStyle Hidden -PassThru

    Wait-Http "http://127.0.0.1:$frontendPort/login"

    Push-Location $frontendDir
    try {
        npx.cmd playwright test
        $testExitCode = $LASTEXITCODE
    } finally {
        Pop-Location
    }
    if ($testExitCode -ne 0) {
        Write-Host '--- Backend stdout ---'
        Get-Content $backendOut -Tail 120 -ErrorAction SilentlyContinue
        Write-Host '--- Backend stderr ---'
        Get-Content $backendErr -Tail 80 -ErrorAction SilentlyContinue
        Write-Host '--- Frontend stdout ---'
        Get-Content $frontendOut -Tail 80 -ErrorAction SilentlyContinue
        Write-Host '--- Frontend stderr ---'
        Get-Content $frontendErr -Tail 80 -ErrorAction SilentlyContinue
        exit $testExitCode
    }
} finally {
    Stop-PortProcess $frontendPort
    Stop-PortProcess $backendPort
    if ($frontendProcess -and -not $frontendProcess.HasExited) {
        Stop-Process -Id $frontendProcess.Id -Force -ErrorAction SilentlyContinue
    }
    if ($backendProcess -and -not $backendProcess.HasExited) {
        Stop-Process -Id $backendProcess.Id -Force -ErrorAction SilentlyContinue
    }
    & $mysql -uroot "--password=$dbPassword" -e "DROP DATABASE IF EXISTS ``$database``;"
    $resolvedTemp = [IO.Path]::GetFullPath($tempRoot)
    $resolvedBase = [IO.Path]::GetFullPath($env:TEMP)
    if ($resolvedTemp.StartsWith($resolvedBase, [StringComparison]::OrdinalIgnoreCase) -and
        (Test-Path -LiteralPath $resolvedTemp)) {
        Remove-Item -LiteralPath $resolvedTemp -Recurse -Force
    }
}
