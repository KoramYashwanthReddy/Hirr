[CmdletBinding()]
param([string]$RepositoryRoot = (Get-Location).Path)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
$checks = [System.Collections.Generic.List[object]]::new()
function Add-Check { param([string]$Id, [string]$Status, [string]$Evidence); $checks.Add([ordered]@{ checkId = $Id; status = $Status; evidence = $Evidence }) }

if (Test-Path (Join-Path $RepositoryRoot 'mvnw.cmd')) { Add-Check 'maven-wrapper' 'PRESENT' 'mvnw.cmd exists' } else { Add-Check 'maven-wrapper' 'BLOCKED' 'mvnw.cmd missing' }
if (Test-Path (Join-Path $RepositoryRoot 'frontend/package.json')) { Add-Check 'frontend-manifest' 'PRESENT' 'frontend/package.json exists' } else { Add-Check 'frontend-manifest' 'BLOCKED' 'frontend/package.json missing' }
if (Test-Path (Join-Path $RepositoryRoot 'src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java')) { Add-Check 'postgres-fixture' 'PRESENT' 'Existing Testcontainers/explicit Postgres fixture exists' } else { Add-Check 'postgres-fixture' 'MISSING' 'Postgres fixture not found' }
if (Test-Path (Join-Path $RepositoryRoot 'pom.xml')) { Add-Check 'backend-build' 'NOT_EXECUTED' 'This script inspects configuration and does not execute Maven' }
if (Test-Path (Join-Path $RepositoryRoot 'frontend/node_modules')) { Add-Check 'frontend-dependencies' 'PRESENT' 'node_modules directory exists' } else { Add-Check 'frontend-dependencies' 'UNVERIFIED' 'Dependency installation was not executed by this inspection script' }

[ordered]@{ schemaVersion = '1.0'; environmentId = 'local-safe-inspection'; repositoryRoot = (Resolve-Path $RepositoryRoot).Path; checks = @($checks); warnings = @('Inspection only; no commands, network destinations, databases, Redis instances, or production resources were executed or modified.') } | ConvertTo-Json -Depth 6
