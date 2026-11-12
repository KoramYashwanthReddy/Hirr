<#
.SYNOPSIS
    Automated validation gate for the HirrApp microservice template and provisioning script.
.DESCRIPTION
    Validates that:
      1. Both microservice-template and library-template exist with compliant file structures.
      2. microservice-template compiles and passes all unit and integration tests.
      3. microservice-template packages into an independently executable Spring Boot fat-jar.
      4. library-template compiles and passes tests as a standard JAR.
      5. provision-microservice.ps1 can scaffold an isolated temporary service that compiles and passes tests.
      6. Cleans up synthetic test services cleanly.
#>
[CmdletBinding()]
param()

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "  HirrApp Microservice Template Validation Suite (Module 42)     " -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$MvnwCmd = Join-Path $RepoRoot "mvnw.cmd"

# Step 1: Validate Directory Structures
Write-Host "[1/5] Checking template asset structures..." -ForegroundColor Green
$RequiredTemplateFiles = @(
    "services\templates\microservice-template\pom.xml",
    "services\templates\microservice-template\Dockerfile",
    "services\templates\microservice-template\.env.example",
    "services\templates\microservice-template\src\main\resources\application.yaml",
    "services\templates\microservice-template\src\main\resources\application-test.yaml",
    "services\templates\microservice-template\src\main\resources\application-prod.yaml",
    "services\templates\library-template\pom.xml",
    "services\templates\library-template\README.md"
)

foreach ($RelFile in $RequiredTemplateFiles) {
    $FullPath = Join-Path $RepoRoot $RelFile
    if (-not (Test-Path $FullPath)) {
        Write-Error "Missing mandatory template file: '$RelFile'"
        exit 1
    }
}
Write-Host "  -> Template files verified successfully." -ForegroundColor Gray

# Step 2: Build & Test Library Template
Write-Host "[2/5] Building & testing Library Template..." -ForegroundColor Green
& $MvnwCmd test -f (Join-Path $RepoRoot "services\templates\library-template\pom.xml") | Out-Host
if ($LASTEXITCODE -ne 0) {
    Write-Error "Library template build failed with exit code $LASTEXITCODE."
    exit 1
}

# Step 3: Build & Test Microservice Template
Write-Host "[3/5] Building & testing Microservice Template..." -ForegroundColor Green
& $MvnwCmd test -f (Join-Path $RepoRoot "services\templates\microservice-template\pom.xml") | Out-Host
if ($LASTEXITCODE -ne 0) {
    Write-Error "Microservice template build failed with exit code $LASTEXITCODE."
    exit 1
}

# Step 4: Package Microservice Template into Fat JAR
Write-Host "[4/5] Packaging Microservice Template executable Fat JAR..." -ForegroundColor Green
& $MvnwCmd package -f (Join-Path $RepoRoot "services\templates\microservice-template\pom.xml") -DskipTests | Out-Host
if ($LASTEXITCODE -ne 0) {
    Write-Error "Microservice template packaging failed with exit code $LASTEXITCODE."
    exit 1
}

$JarPath = Join-Path $RepoRoot "services\templates\microservice-template\target\hyrrapp-template-service-0.0.1-SNAPSHOT.jar"
if (-not (Test-Path $JarPath)) {
    Write-Error "Fat JAR not generated at expected location: '$JarPath'."
    exit 1
}
$JarSizeMb = [math]::Round((Get-Item $JarPath).Length / 1MB, 2)
Write-Host "  -> Successfully packaged executable Fat JAR ($JarSizeMb MB)." -ForegroundColor Gray

# Step 5: Smoke Test Scaffolding via provision-microservice.ps1
Write-Host "[5/5] Smoke-testing service generator script..." -ForegroundColor Green
$SyntheticServiceName = "goldenpath-smoke-test"
$SyntheticDir = Join-Path $RepoRoot "services\hyrrapp-$SyntheticServiceName"

try {
    if (Test-Path $SyntheticDir) {
        Remove-Item -Path $SyntheticDir -Recurse -Force
    }

    & (Join-Path $RepoRoot "scripts\services\provision-microservice.ps1") `
        -ServiceName $SyntheticServiceName `
        -PackageName "com.hyrrapp.smoke" `
        -Port 8099 `
        -WithDatabase `
        -WithRedis | Out-Host

    Write-Host "  -> Testing compilation of scaffolded synthetic service..." -ForegroundColor Gray
    & $MvnwCmd test -f (Join-Path $SyntheticDir "pom.xml") | Out-Host
    if ($LASTEXITCODE -ne 0) {
        Write-Error "Scaffolded synthetic service build failed with exit code $LASTEXITCODE."
        exit 1
    }
    Write-Host "  -> Scaffolded synthetic service compiled and passed all tests!" -ForegroundColor Gray
} finally {
    if (Test-Path $SyntheticDir) {
        Write-Host "  -> Cleaning up temporary synthetic service directory..." -ForegroundColor Gray
        Remove-Item -Path $SyntheticDir -Recurse -Force
    }
}

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "  MODULE 42 TEMPLATE VALIDATION: PASS                            " -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

