param(
    [string]$Tests = 'GrantBoundaryPostgresIntegrationTest'
)

$ErrorActionPreference = 'Stop'
$containerName = 'hyrrapp-pg-test-' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$databaseName = 'hyrrapp_ephemeral_test'
$databaseUser = 'test_runner'
$databasePassword = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$created = $false

try {
    $containerId = docker run -d --rm --name $containerName -p '127.0.0.1::5432' `
        -e "POSTGRES_DB=$databaseName" -e "POSTGRES_USER=$databaseUser" `
        -e "POSTGRES_PASSWORD=$databasePassword" postgres:16-alpine
    if ($LASTEXITCODE -ne 0 -or -not $containerId) {
        throw 'Disposable PostgreSQL container could not be started.'
    }
    $created = $true
    $publishedPort = (docker port $containerName '5432/tcp').Trim().Split(':')[-1]
    if ($LASTEXITCODE -ne 0 -or $publishedPort -notmatch '^\d+$' -or $publishedPort -eq '5432') {
        throw 'Could not verify an isolated random loopback port.'
    }
    $deadline = (Get-Date).AddSeconds(60)
    do {
        docker exec $containerName pg_isready -U $databaseUser -d $databaseName 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Milliseconds 500
    } while ((Get-Date) -lt $deadline)
    if ($LASTEXITCODE -ne 0) { throw 'Disposable PostgreSQL did not become ready.' }

    & "$PSScriptRoot\..\..\mvnw.cmd" test "-Dtest=$Tests" '-Dpostgres.test.required=true' `
        "-Dtest.postgres.url=jdbc:postgresql://127.0.0.1:$publishedPort/$databaseName" `
        "-Dtest.postgres.user=$databaseUser" "-Dtest.postgres.password=$databasePassword"
    if ($LASTEXITCODE -ne 0) { throw "Maven tests failed with exit code $LASTEXITCODE." }
} finally {
    if ($created) { docker rm -f $containerName | Out-Null }
}
