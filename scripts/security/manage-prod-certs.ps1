#!/usr/bin/env pwsh
<#
.SYNOPSIS
  HirrApp Production TLS Certificate Lifecycle Management Script.
  Supports: generate, check-expiry, rotate.
.NOTES
  Never commit generated *.key, *.crt, or *.p12 files under deploy/prod/certs/.
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("generate", "check-expiry", "rotate")]
    [string]$Action,

    [string]$CertDir = "deploy/prod/certs",
    [int]$DaysValid = 365,
    [int]$WarnDays = 30
)

$ErrorActionPreference = "Stop"

function Resolve-Tool($Name, $Fallbacks) {
    $cmd = Get-Command $Name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    foreach ($f in $Fallbacks) {
        if (Test-Path $f) { return $f }
    }
    throw "Required tool '$Name' was not found on PATH or standard locations."
}

function Invoke-Native {
    param([string]$Exe, [string[]]$ToolArgs)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        & $Exe @ToolArgs 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "$Exe failed with exit code $LASTEXITCODE" }
    } finally {
        $ErrorActionPreference = $prev
    }
}

$OpenSsl = Resolve-Tool "openssl" @(
    "C:\Program Files\Git\usr\bin\openssl.exe",
    "C:\Program Files\Git\mingw64\bin\openssl.exe"
)

if ($Action -eq "check-expiry") {
    if (-not (Test-Path $CertDir)) {
        throw "Certificate directory not found: $CertDir"
    }
    $certs = Get-ChildItem -Path $CertDir -Filter "*.crt"
    if ($certs.Count -eq 0) {
        Write-Warning "No .crt files found in $CertDir"
        exit 1
    }
    $warnSeconds = $WarnDays * 86400
    $hasExpiring = $false
    foreach ($cert in $certs) {
        $endDate = & $OpenSsl x509 -in $cert.FullName -noout -enddate
        & $OpenSsl x509 -in $cert.FullName -noout -checkend $warnSeconds | Out-Null
        if ($LASTEXITCODE -ne 0) {
            Write-Warning "[EXPIRING SOON] $($cert.Name): $endDate"
            $hasExpiring = $true
        } else {
            Write-Host "[OK] $($cert.Name): $endDate"
        }
    }
    if ($hasExpiring) { exit 2 }
    exit 0
}

$Keytool = Resolve-Tool "keytool" @(
    "C:\Program Files\Java\jdk-21.0.12.1\bin\keytool.exe"
)

$TruststorePass = $env:CERT_TRUSTSTORE_PASSWORD
if ([string]::IsNullOrWhiteSpace($TruststorePass)) {
    throw "CERT_TRUSTSTORE_PASSWORD environment variable must be set (never hardcode passwords)."
}

New-Item -ItemType Directory -Force -Path $CertDir | Out-Null

$CaKey = Join-Path $CertDir "ca.key"
$CaCrt = Join-Path $CertDir "ca.crt"

if ($Action -eq "generate" -or -not (Test-Path $CaKey) -or -not (Test-Path $CaCrt)) {
    Write-Host "Generating internal CA certificate..."
    Invoke-Native $OpenSsl @("genrsa", "-out", $CaKey, "4096")
    Invoke-Native $OpenSsl @("req", "-x509", "-new", "-nodes", "-key", $CaKey, "-sha256", "-days", "1825", "-subj", "/CN=HirrApp-Internal-Prod-CA/O=HirrApp", "-out", $CaCrt)
}

$Services = @(
    @{ Name = "postgres";   Cn = "postgres-prod";   San = "DNS:postgres-prod,DNS:localhost,IP:127.0.0.1" },
    @{ Name = "redis";      Cn = "redis-prod";      San = "DNS:redis-prod,DNS:localhost,IP:127.0.0.1" },
    @{ Name = "kafka";      Cn = "kafka-prod";      San = "DNS:kafka-prod,DNS:localhost,IP:127.0.0.1" },
    @{ Name = "opensearch"; Cn = "opensearch-prod"; San = "DNS:opensearch-prod,DNS:localhost,IP:127.0.0.1" },
    @{ Name = "admin";      Cn = "admin";           San = "DNS:localhost,IP:127.0.0.1" }
)

foreach ($svc in $Services) {
    $name = $svc.Name
    $rawKey = Join-Path $CertDir "$name.raw.key"
    $key = Join-Path $CertDir "$name.key"
    $csr = Join-Path $CertDir "$name.csr"
    $crt = Join-Path $CertDir "$name.crt"
    $ext = Join-Path $CertDir "$name.ext"

    "subjectAltName=$($svc.San)`nextendedKeyUsage=serverAuth,clientAuth" | Set-Content -Path $ext -Encoding Ascii
    Invoke-Native $OpenSsl @("genrsa", "-out", $rawKey, "2048")
    # Convert to PKCS#8 unencrypted key for compatibility with OpenSearch 2.x, PostgreSQL, and Redis
    Invoke-Native $OpenSsl @("pkcs8", "-topk8", "-inform", "PEM", "-outform", "PEM", "-nocrypt", "-in", $rawKey, "-out", $key)
    Invoke-Native $OpenSsl @("req", "-new", "-key", $key, "-subj", "/CN=$($svc.Cn)/O=HirrApp", "-out", $csr)
    Invoke-Native $OpenSsl @("x509", "-req", "-in", $csr, "-CA", $CaCrt, "-CAkey", $CaKey, "-CAcreateserial", "-out", $crt, "-days", "$DaysValid", "-sha256", "-extfile", $ext)
    Remove-Item -Force $rawKey, $csr, $ext
}

$KafkaKeystore = Join-Path $CertDir "kafka-keystore.p12"
$KafkaTruststore = Join-Path $CertDir "kafka-truststore.p12"
Invoke-Native $OpenSsl @("pkcs12", "-export", "-in", (Join-Path $CertDir "kafka.crt"), "-inkey", (Join-Path $CertDir "kafka.key"), "-certfile", $CaCrt, "-name", "kafka-prod", "-out", $KafkaKeystore, "-passout", "pass:$TruststorePass")

if (Test-Path $KafkaTruststore) { Remove-Item -Force $KafkaTruststore }
Invoke-Native $Keytool @("-importcert", "-noprompt", "-trustcacerts", "-alias", "hirrapp-ca", "-file", $CaCrt, "-keystore", $KafkaTruststore, "-storetype", "PKCS12", "-storepass", $TruststorePass)

Write-Host "Certificate lifecycle operation '$Action' completed in $CertDir."
