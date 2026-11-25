param(
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '..\release')
)

$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$timestamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$bundleName = "competition-system-$timestamp"
$staging = Join-Path $OutputDirectory $bundleName

New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null

Push-Location (Join-Path $root 'backend')
try {
    mvn -q -DskipTests package
} finally {
    Pop-Location
}

Push-Location (Join-Path $root 'frontend')
try {
    npm ci
    npm run build
} finally {
    Pop-Location
}

New-Item -ItemType Directory -Path (Join-Path $staging 'app') -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $staging 'frontend') -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $staging 'sql') -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $staging 'sql\migrations') -Force | Out-Null

Copy-Item (Join-Path $root 'backend\target\competition-system-1.0.0.jar') `
    (Join-Path $staging 'app\competition-system.jar')
Copy-Item (Join-Path $root 'frontend\dist\*') `
    (Join-Path $staging 'frontend') -Recurse
Copy-Item (Join-Path $root 'deploy') `
    (Join-Path $staging 'deploy') -Recurse
Copy-Item (Join-Path $root 'sql\production-schema.sql') `
    (Join-Path $staging 'sql\production-schema.sql')
Copy-Item (Join-Path $root 'sql\migrations\*') `
    (Join-Path $staging 'sql\migrations') -Recurse

$archive = "$staging.zip"
Compress-Archive -Path (Join-Path $staging '*') -DestinationPath $archive -Force

Write-Output "Release package: $archive"
