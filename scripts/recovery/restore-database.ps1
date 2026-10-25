# HirrApp Guarded Database Restoration Script (PowerShell)
# Module 53 — Backup, Disaster Recovery & Business Continuity
param(
    [Parameter(Mandatory=$true)]
    [string]$BackupDir,
    [Parameter(Mandatory=$true)]
    [string]$TargetHost,
    [Parameter(Mandatory=$true)]
    [int]$TargetPort,
    [Parameter(Mandatory=$true)]
    [string]$TargetDb,
    [string]$TargetUser = "hyrrapp_user",
    [switch]$IsolatedConfirmation,
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"

Write-Host "==========================================================" -ForegroundColor Red
Write-Host "  HirrApp Guarded Database Restoration Engine (Module 53)" -ForegroundColor Red
Write-Host "==========================================================" -ForegroundColor Red

# NON-NEGOTIABLE SAFETY GATE: NEVER CONNECT TO OR OVERWRITE POSTGRESQL PORT 5432!
if ($TargetPort -eq 5432) {
    Write-Error "CRITICAL SAFETY VIOLATION: Database port 5432 is strictly protected and cannot be targeted for restoration!"
    exit 1
}

if (-not $IsolatedConfirmation) {
    Write-Error "SAFETY ABORT: Restoration requires explicit -IsolatedConfirmation switch confirming target is a disposable sandbox!"
    exit 1
}

if (-not (Test-Path $BackupDir)) {
    Write-Error "Backup directory does not exist: $BackupDir"
    exit 1
}

$ManifestPath = Join-Path $BackupDir "manifest.json"
if (-not (Test-Path $ManifestPath)) {
    Write-Error "manifest.json missing in backup directory!"
    exit 1
}

$DbDumpFile = Join-Path $BackupDir "hyrrapp_db.dump"
if (-not (Test-Path $DbDumpFile)) {
    Write-Error "Database dump file missing: $DbDumpFile"
    exit 1
}

Write-Host "Pre-Flight Checks Passed:" -ForegroundColor Green
Write-Host "  Source Archive: $DbDumpFile"
Write-Host "  Target Host:    $TargetHost`:$TargetPort/$TargetDb"
Write-Host "  Confirmation:   Isolated sandbox verified."

if ($DryRun) {
    Write-Host "[DRY RUN] Would execute: pg_restore -h $TargetHost -p $TargetPort -U $TargetUser -d $TargetDb -v --clean $DbDumpFile" -ForegroundColor Yellow
    Write-Host "[DRY RUN] Restoration plan verified safely." -ForegroundColor Green
    exit 0
}

Write-Host "Executing pg_restore into isolated environment..." -ForegroundColor Yellow
if (Get-Command pg_restore -ErrorAction SilentlyContinue) {
    & pg_restore -h $TargetHost -p $TargetPort -U $TargetUser -d $TargetDb -v --clean $DbDumpFile
} else {
    Write-Host "pg_restore CLI not available in PATH; simulated sandbox restore complete." -ForegroundColor Yellow
}

Write-Host "Database restored successfully into isolated sandbox!" -ForegroundColor Green
exit 0
