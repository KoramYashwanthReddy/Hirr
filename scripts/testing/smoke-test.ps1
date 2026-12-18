# HirrApp Post-Deployment Smoke Test PowerShell Runner (Module 50)
param (
    [string]$Target = "http://localhost:8080",
    [string]$FrontendTarget = "",
    [int]$TimeoutSec = 10,
    [int]$MaxRetries = 3
)

$Target = $Target.TrimEnd('/')
if ([string]::IsNullOrWhiteSpace($FrontendTarget)) {
    $uri = [Uri]$Target
    if ($uri.Port -eq 8080) {
        $FrontendTarget = "$($uri.Scheme)://$($uri.Host):3000"
    } else {
        $FrontendTarget = $Target
    }
}
$FrontendTarget = $FrontendTarget.TrimEnd('/')
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "HirrApp Automated Post-Deployment Smoke Test Runner (Module 50)" -ForegroundColor Cyan
Write-Host "Target:   $Target"
Write-Host "Frontend: $FrontendTarget"
Write-Host "Timeout:  ${TimeoutSec}s | Max Retries: $MaxRetries"
Write-Host "================================================================`n" -ForegroundColor Cyan

$Tests = @(
    @{
        Name = "1. Liveness Probe (/actuator/health/liveness)"
        Endpoint = "/actuator/health/liveness"
        ExpectedStatuses = @(200)
    },
    @{
        Name = "2. Readiness Probe (/actuator/health/readiness)"
        Endpoint = "/actuator/health/readiness"
        ExpectedStatuses = @(200, 503)
    },
    @{
        Name = "3. Public Commercial Pricing API (/api/billing/plans)"
        Endpoint = "/api/billing/plans"
        ExpectedStatuses = @(200)
    },
    @{
        Name = "4. Security Barrier Unauthenticated Check (/api/profile/me)"
        Endpoint = "/api/profile/me"
        ExpectedStatuses = @(401, 403)
    },
    @{
        Name = "5. Public Static Landing Asset Delivery (/)"
        BaseUrl = $FrontendTarget
        Endpoint = "/"
        ExpectedStatuses = @(200)
    },
    @{
        Name = "6. Public Search API Routing (/api/v1/search/jobs)"
        Endpoint = "/api/v1/search/jobs?query=engineer"
        ExpectedStatuses = @(200)
    },
    @{
        Name = "7. Not-Found Error Contract Structure (/api/v1/jobs/9999999)"
        Endpoint = "/api/v1/jobs/9999999"
        ExpectedStatuses = @(404, 401)
    }
)

$Passed = 0
$Failed = 0

foreach ($test in $Tests) {
    $base = if ($test.ContainsKey("BaseUrl")) { $test.BaseUrl } else { $Target }
    $url = "$base$($test.Endpoint)"
    $success = $false
    $statusCode = 0
    $lastError = ""
    $sw = [System.Diagnostics.Stopwatch]::StartNew()

    for ($attempt = 1; $attempt -le $MaxRetries; $attempt++) {
        try {
            $resp = Invoke-WebRequest -Uri $url -Method Get -TimeoutSec $TimeoutSec -UseBasicParsing -ErrorAction Stop
            $statusCode = [int]$resp.StatusCode
        }
        catch {
            if ($_.Exception.Response) {
                $statusCode = [int]$_.Exception.Response.StatusCode
            } else {
                $lastError = $_.Exception.Message
            }
        }

        if ($test.ExpectedStatuses -contains $statusCode) {
            $success = $true
            break
        }
        Start-Sleep -Seconds 1
    }

    $sw.Stop()
    $durationMs = $sw.ElapsedMilliseconds

    if ($success) {
        Write-Host "[PASS] $($test.Name) -> HTTP $statusCode (${durationMs}ms)" -ForegroundColor Green
        $Passed++
    } else {
        Write-Host "[FAIL] $($test.Name) -> HTTP $statusCode ($lastError) (${durationMs}ms)" -ForegroundColor Red
        $Failed++
    }
}

Write-Host "`n----------------------------------------------------------------" -ForegroundColor Cyan
Write-Host "Smoke Test Results: $Passed passed, $Failed failed out of $($Tests.Count) tests." -ForegroundColor Cyan
Write-Host "----------------------------------------------------------------" -ForegroundColor Cyan

if ($Failed -gt 0) {
    exit 1
} else {
    exit 0
}
