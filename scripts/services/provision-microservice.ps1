<#
.SYNOPSIS
    Provisions a new microservice from the canonical HirrApp microservice template.
.DESCRIPTION
    Scaffolds a production-ready, independently deployable Spring Boot 4.1 / Java 21 microservice
    adhering to the HirrApp Golden Path standards. Validates service name, package structure, and ports,
    clones template assets, customizes package trees, and wires optional persistence or caching dependencies.
.PARAMETER ServiceName
    Short name of the service without 'hyrrapp-' prefix (e.g. 'analytics-service', 'assessment-service').
.PARAMETER PackageName
    Base Java package (e.g. 'com.hyrrapp.analytics').
.PARAMETER Port
    Default HTTP server port (e.g. 8085).
.PARAMETER WithDatabase
    Switch to include Spring Data JPA, PostgreSQL driver, and H2 test database.
.PARAMETER WithRedis
    Switch to include Spring Data Redis and connection pool.
.EXAMPLE
    .\scripts\services\provision-microservice.ps1 -ServiceName "analytics-service" -PackageName "com.hyrrapp.analytics" -Port 8085
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$ServiceName,

    [Parameter(Mandatory = $true)]
    [string]$PackageName,

    [Parameter(Mandatory = $false)]
    [int]$Port = 8085,

    [Parameter(Mandatory = $false)]
    [switch]$WithDatabase,

    [Parameter(Mandatory = $false)]
    [switch]$WithRedis
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "  HirrApp Microservices Provisioning Engine (Module 42)          " -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan

# 1. Validation
$CleanServiceName = $ServiceName.ToLower().Trim()
if ($CleanServiceName.StartsWith("hyrrapp-")) {
    $CleanServiceName = $CleanServiceName.Substring(8)
}

if ($CleanServiceName -notmatch '^[a-z0-9-]+$') {
    Write-Error "Invalid ServiceName '$ServiceName'. Must only contain lowercase alphanumeric characters and hyphens."
    exit 1
}

if ($PackageName -notmatch '^[a-z][a-z0-9_]*(\.[a-z0-9_]+)+$') {
    Write-Error "Invalid PackageName '$PackageName'. Must be a valid Java package name."
    exit 1
}

if ($Port -lt 1024 -or $Port -gt 65535) {
    Write-Error "Port must be within valid unprivileged range (1024-65535)."
    exit 1
}

$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$TemplateDir = Join-Path $RepoRoot "services\templates\microservice-template"
$TargetDirName = "hyrrapp-$CleanServiceName"
$TargetDir = Join-Path $RepoRoot "services\$TargetDirName"

if (-not (Test-Path $TemplateDir)) {
    Write-Error "Template directory not found at '$TemplateDir'."
    exit 1
}

if (Test-Path $TargetDir) {
    Write-Error "Target service directory '$TargetDir' already exists. Aborting to avoid accidental overwrite."
    exit 1
}

Write-Host "[1/6] Validated inputs: Service=hyrrapp-$CleanServiceName, Package=$PackageName, Port=$Port" -ForegroundColor Green

# 2. Copy Template Directory
Write-Host "[2/6] Scaffolding directory tree at '$TargetDir'..." -ForegroundColor Green
Copy-Item -Path $TemplateDir -Destination $TargetDir -Recurse

# Clean any copied build artifacts
$CopiedTarget = Join-Path $TargetDir "target"
if (Test-Path $CopiedTarget) {
    Remove-Item -Path $CopiedTarget -Recurse -Force
}

# 3. Customize pom.xml
Write-Host "[3/6] Customizing Maven pom.xml..." -ForegroundColor Green
$PomPath = Join-Path $TargetDir "pom.xml"
$PomContent = Get-Content -Path $PomPath -Raw

$PomContent = $PomContent.Replace("<artifactId>hyrrapp-template-service</artifactId>", "<artifactId>hyrrapp-$CleanServiceName</artifactId>")
$PomContent = $PomContent.Replace("<relativePath>../../pom.xml</relativePath>", "<relativePath>../pom.xml</relativePath>")
$PomContent = $PomContent.Replace("<name>HirrApp Standard Microservice Template</name>", "<name>HirrApp $($CleanServiceName.ToUpper()) Service</name>")
$PomContent = $PomContent.Replace("<description>Canonical production-grade microservice template for HirrApp ecosystem (Module 42)</description>", "<description>Independently deployable $CleanServiceName microservice</description>")

if ($WithDatabase) {
    $DbDeps = @"
        <!-- Database Persistence (Added via provision-microservice) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-jpa</artifactId>
        </dependency>
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <scope>runtime</scope>
        </dependency>
        <dependency>
            <groupId>com.h2database</groupId>
            <artifactId>h2</artifactId>
            <scope>runtime</scope>
        </dependency>
"@
    $PomContent = $PomContent.Replace("<!-- Developer Tooling -->", "$DbDeps`n        <!-- Developer Tooling -->")
}

if ($WithRedis) {
    $RedisDeps = @"
        <!-- Distributed Cache & Locking (Added via provision-microservice) -->
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.apache.commons</groupId>
            <artifactId>commons-pool2</artifactId>
        </dependency>
"@
    $PomContent = $PomContent.Replace("<!-- Developer Tooling -->", "$RedisDeps`n        <!-- Developer Tooling -->")
}

Set-Content -Path $PomPath -Value $PomContent

# 4. Reorganize Java Package Directories
Write-Host "[4/6] Reorganizing Java package hierarchy to '$PackageName'..." -ForegroundColor Green
$PackageRelPath = $PackageName.Replace('.', '\')

# Main Java source
$OldMainDir = Join-Path $TargetDir "src\main\java\com\hyrrapp\template"
$NewMainDir = Join-Path $TargetDir "src\main\java\$PackageRelPath"
if ($OldMainDir -ne $NewMainDir) {
    New-Item -ItemType Directory -Path $NewMainDir -Force | Out-Null
    Get-ChildItem -Path $OldMainDir | ForEach-Object {
        Move-Item -Path $_.FullName -Destination $NewMainDir -Force
    }
    Remove-Item -Path (Join-Path $TargetDir "src\main\java\com\hyrrapp\template") -Recurse -Force
}

# Test Java source
$OldTestDir = Join-Path $TargetDir "src\test\java\com\hyrrapp\template"
$NewTestDir = Join-Path $TargetDir "src\test\java\$PackageRelPath"
if ($OldTestDir -ne $NewTestDir) {
    New-Item -ItemType Directory -Path $NewTestDir -Force | Out-Null
    Get-ChildItem -Path $OldTestDir | ForEach-Object {
        Move-Item -Path $_.FullName -Destination $NewTestDir -Force
    }
    Remove-Item -Path (Join-Path $TargetDir "src\test\java\com\hyrrapp\template") -Recurse -Force
}

# 5. Replace Package Declarations and Class Names in Source Files
Write-Host "[5/6] Updating Java sources and configuration tokens..." -ForegroundColor Green
$JavaFiles = Get-ChildItem -Path $TargetDir -Recurse -Filter "*.java"
foreach ($File in $JavaFiles) {
    $Content = Get-Content -Path $File.FullName -Raw
    $Content = $Content.Replace("com.hyrrapp.template", $PackageName)
    $Content = $Content.Replace("hyrrapp-template-service", "hyrrapp-$CleanServiceName")
    Set-Content -Path $File.FullName -Value $Content
}

# Config YAML files
$YamlFiles = Get-ChildItem -Path (Join-Path $TargetDir "src\main\resources") -Filter "*.yaml"
foreach ($File in $YamlFiles) {
    $Content = Get-Content -Path $File.FullName -Raw
    $Content = $Content.Replace("hyrrapp-template-service", "hyrrapp-$CleanServiceName")
    $Content = $Content.Replace("SERVER_PORT:8080", "SERVER_PORT:$Port")
    $Content = $Content.Replace("com.hyrrapp.template", $PackageName)
    Set-Content -Path $File.FullName -Value $Content
}

# Dockerfile
$DockerfilePath = Join-Path $TargetDir "Dockerfile"
if (Test-Path $DockerfilePath) {
    $Content = Get-Content -Path $DockerfilePath -Raw
    $Content = $Content.Replace("hyrrapp-template-service", "hyrrapp-$CleanServiceName")
    $Content = $Content.Replace("EXPOSE 8080", "EXPOSE $Port")
    $Content = $Content.Replace("http://localhost:8080", "http://localhost:$Port")
    Set-Content -Path $DockerfilePath -Value $Content
}

# .env.example
$EnvPath = Join-Path $TargetDir ".env.example"
if (Test-Path $EnvPath) {
    $Content = Get-Content -Path $EnvPath -Raw
    $DbName = $CleanServiceName.Replace('-', '_')
    $Content = $Content.Replace("SERVER_PORT=8080", "SERVER_PORT=$Port")
    $Content = $Content.Replace("hyrrapp_template_db", "hyrrapp_${DbName}_db")
    Set-Content -Path $EnvPath -Value $Content
}

Write-Host "[6/6] Successfully provisioned service 'hyrrapp-$CleanServiceName'!" -ForegroundColor Cyan
Write-Host ""
Write-Host "Next steps for developer:" -ForegroundColor Yellow
Write-Host "  1. Add '<module>$TargetDirName</module>' to 'services/pom.xml' under <modules>."
Write-Host "  2. Test compilation: .\mvnw.cmd test -f services/$TargetDirName/pom.xml"
Write-Host "  3. Build fat JAR: .\mvnw.cmd package -f services/$TargetDirName/pom.xml"
Write-Host "=================================================================" -ForegroundColor Cyan

