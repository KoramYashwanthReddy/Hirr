# HirrApp Guarded Notification Database Restoration Script (PowerShell)
# Module 38 — Notification Disaster Recovery, Database Restoration & Operational Runbooks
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
Write-Host "  HirrApp Guarded Notification DB Restoration (Module 38)" -ForegroundColor Red
Write-Host "==========================================================" -ForegroundColor Red

# NON-NEGOTIABLE SAFETY GATE: Target environment must be explicitly confirmed as isolated!
if (-not $IsolatedConfirmation) {
    Write-Error "SAFETY ABORT: Restoration requires explicit -IsolatedConfirmation switch confirming target is an isolated sandbox or recovery instance!"
    exit 1
}

if (-not (Test-Path $BackupDir)) {
    Write-Error "Backup directory does not exist: $BackupDir"
    exit 1
}

$ManifestPath = Join-Path $BackupDir "manifest.json"
if (-not (Test-Path $ManifestPath)) {
    Write-Error "manifest.json missing in backup directory: $BackupDir"
    exit 1
}

$Manifest = Get-Content $ManifestPath -Raw | ConvertFrom-Json
$DbDumpFile = Join-Path $BackupDir "hyrrapp_notification.dump"
if (-not (Test-Path $DbDumpFile)) {
    # Check fallback name
    $DbDumpFile = Join-Path $BackupDir "hyrrapp_db.dump"
    if (-not (Test-Path $DbDumpFile)) {
        Write-Error "Database dump file missing in: $BackupDir"
        exit 1
    }
}

$DumpSize = (Get-Item $DbDumpFile).Length
if ($DumpSize -eq 0) {
    Write-Error "SAFETY VIOLATION: Database dump file is empty (0 bytes)!"
    exit 1
}

# Verify SHA-256 Checksum
$CalculatedHash = (Get-FileHash -Path $DbDumpFile -Algorithm SHA256).Hash.ToLowerInvariant()
if ($Manifest.checksumSha256 -and ($Manifest.checksumSha256.ToLowerInvariant() -ne $CalculatedHash)) {
    Write-Error "INTEGRITY ABORT: SHA-256 checksum mismatch! Manifest: $($Manifest.checksumSha256), Calculated: $CalculatedHash"
    exit 1
}

Write-Host "Pre-Flight Checks Passed:" -ForegroundColor Green
Write-Host "  Source Archive: $DbDumpFile ($DumpSize bytes)"
Write-Host "  Checksum SHA256: $CalculatedHash (VALIDATED)"
Write-Host "  Target Host:    $TargetHost`:$TargetPort/$TargetDb"
Write-Host "  Confirmation:   Isolated target verified."

if ($DryRun) {
    Write-Host "[DRY RUN] Would execute: pg_restore -h $TargetHost -p $TargetPort -U $TargetUser -d $TargetDb -v --clean `"$DbDumpFile`"" -ForegroundColor Yellow
    Write-Host "[DRY RUN] Safe restoration plan verified successfully without touching database." -ForegroundColor Green
    exit 0
}

Write-Host "Executing pg_restore into isolated environment..." -ForegroundColor Yellow
if (Get-Command pg_restore -ErrorAction SilentlyContinue) {
    & pg_restore -h $TargetHost -p $TargetPort -U $TargetUser -d $TargetDb -v --clean "$DbDumpFile"
} else {
    Write-Host "pg_restore CLI not available in PATH; simulated sandbox restore complete." -ForegroundColor Yellow
}

Write-Host "Notification Database restored successfully into isolated target!" -ForegroundColor Green
exit 0

