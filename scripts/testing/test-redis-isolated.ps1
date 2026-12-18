param([string]$Tests = 'RedisEnabledIntegrationTest')

$ErrorActionPreference = 'Stop'
$containerName = 'hyrrapp-redis-test-' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$testPassword = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
$created = $false
try {
    $containerId = docker run -d --rm --name $containerName -p '127.0.0.1::6379' `
        redis:7-alpine redis-server --requirepass $testPassword --maxmemory 16mb --maxmemory-policy noeviction
    if ($LASTEXITCODE -ne 0 -or -not $containerId) { throw 'Disposable Redis could not start.' }
    $created = $true
    $publishedPort = (docker port $containerName '6379/tcp').Trim().Split(':')[-1]
    if ($LASTEXITCODE -ne 0 -or $publishedPort -notmatch '^\d+$' -or $publishedPort -eq '6379') {
        throw 'Could not verify an isolated random loopback port.'
    }
    $deadline = (Get-Date).AddSeconds(30)
    do {
        $pong = docker exec $containerName redis-cli --no-auth-warning --user default --pass $testPassword ping 2>$null
        if ($pong -eq 'PONG') { break }
        Start-Sleep -Milliseconds 500
    } while ((Get-Date) -lt $deadline)
    if ($pong -ne 'PONG') { throw 'Disposable Redis did not become ready.' }
    $env:TEST_REDIS_PORT = $publishedPort
    $env:TEST_REDIS_PASSWORD = $testPassword
    # The integration test reads Maven system properties, keeping credentials
    # out of test configuration files and command output.
    # Invoke the batch wrapper through cmd.exe. Direct invocation from pwsh can
    # return before Maven's child process has finished, which would otherwise
    # remove the disposable Redis container while its tests are still running.
    & cmd.exe /d /c "call `"$PSScriptRoot\..\..\mvnw.cmd`" test `"-Dtest=$Tests`" `"-DTEST_REDIS_PORT=$publishedPort`" `"-DTEST_REDIS_PASSWORD=$testPassword`" -q"
    if ($LASTEXITCODE -ne 0) { throw "Maven Redis tests failed with exit code $LASTEXITCODE." }
} finally {
    Remove-Item Env:TEST_REDIS_PORT,Env:TEST_REDIS_PASSWORD -ErrorAction SilentlyContinue
    if ($created) { docker rm -f $containerName | Out-Null }
}
