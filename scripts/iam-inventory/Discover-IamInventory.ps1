[CmdletBinding()]
param(
    [Parameter(Mandatory = $false)]
    [string]$RepositoryRoot = (Get-Location).Path,
    [Parameter(Mandatory = $false)]
    [string]$RepositoryCommit = "UNKNOWN"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"
$items = [System.Collections.Generic.List[object]]::new()
$traceability = [System.Collections.Generic.List[object]]::new()
$findings = [System.Collections.Generic.List[object]]::new()
$sequence = 0

function Add-InventoryItem {
    param([string]$Category, [string]$NativeIdentifier, [string]$Owner, [string]$Source, [string]$Status = "CURRENT_UNVERIFIED", [string]$Confidence = "SUPPLEMENTARY")
    $script:sequence++
    $id = "M02-$($Category.ToUpperInvariant())-$($script:sequence.ToString('D7'))"
    $script:items.Add([ordered]@{
        inventoryId = $id; category = $Category; nativeIdentifier = $NativeIdentifier
        authority = "Module-01-authority-observation"; owner = $Owner; source = $Source
        scope = "UNVERIFIED"; status = $Status; confidence = $Confidence
        evidence = "Controlled source scan; runtime enforcement not proven"; roadmapModule = "Module 02"
    })
}

$roots = @(
    (Join-Path $RepositoryRoot "src/main/java"),
    (Join-Path $RepositoryRoot "services")
) | Where-Object { Test-Path -LiteralPath $_ }
$javaFiles = foreach ($root in $roots) { Get-ChildItem -LiteralPath $root -Recurse -File -Filter *.java }

foreach ($file in $javaFiles) {
    $relative = $file.FullName.Substring($RepositoryRoot.Length).TrimStart('\', '/')
    $text = Get-Content -LiteralPath $file.FullName -Raw
    if ($file.Name -like '*Controller.java') {
        Add-InventoryItem "API_ENDPOINT" $file.BaseName $file.DirectoryName $relative
    }
    if ($text -match '(?m)enum\s+(Role|CompanyRole|WorkspaceRole|SupportRole|Permission|.*Scope)\b') {
        Add-InventoryItem "ROLE_OR_SCOPE_DEFINITION" $file.BaseName $file.DirectoryName $relative "CURRENT_UNVERIFIED" "STRUCTURED_SOURCE"
    }
    if ($file.Name -match '(?i)permission|authority|entitlement') {
        Add-InventoryItem "PERMISSION_CATALOG" $file.BaseName $file.DirectoryName $relative
    }
    if ($text -match '@PreAuthorize|hasRole\(|hasAuthority\(|is[A-Z][A-Za-z]+\(') {
        Add-InventoryItem "AUTHORIZATION_ENFORCEMENT" $file.BaseName $file.DirectoryName $relative
    }
    if ($text -match '(?i)tenant|companyId|X-Company-ID|TenantContext') {
        Add-InventoryItem "TENANT_ENFORCEMENT" $file.BaseName $file.DirectoryName $relative
    }
    if ($text -match '(?i)WebSocket|WebSocketMessageBroker|Stomp') {
        Add-InventoryItem "WEBSOCKET_AUTHORIZATION" $file.BaseName $file.DirectoryName $relative
    }
    if ($text -match '(?i)@Scheduled|@Async|Quartz|JobDetail|TaskExecutor') {
        Add-InventoryItem "BACKGROUND_AUTHORIZATION" $file.BaseName $file.DirectoryName $relative
    }
    if ($file.FullName -match '\\src\\test\\|\\src\\integrationTest\\') {
        if ($text -match '(?i)security|authoriz|permission|tenant|role') {
            Add-InventoryItem "AUTHORIZATION_TEST" $file.BaseName $file.DirectoryName $relative
        }
    }
}

$frontendRoot = Join-Path $RepositoryRoot "frontend/src"
if (Test-Path -LiteralPath $frontendRoot) {
    $frontendFiles = Get-ChildItem -LiteralPath $frontendRoot -Recurse -File -Include *.tsx,*.ts,*.jsx,*.js
    foreach ($file in $frontendFiles) {
        $relative = $file.FullName.Substring($RepositoryRoot.Length).TrimStart('\', '/')
        $text = Get-Content -LiteralPath $file.FullName -Raw
        if ($text -match '(?m)\bpath\s*:\s*["'']([^"'']+)["'']') {
            Add-InventoryItem "FRONTEND_ROUTE" $Matches[1] $file.DirectoryName $relative
        }
        if ($text -match '(?i)permission|hasRole|can[A-Z]|authorize|security') {
            Add-InventoryItem "FRONTEND_AUTHORIZATION_ACTION" $file.BaseName $file.DirectoryName $relative
        }
        if ($file.FullName -match '\\features\\roles\\') {
            Add-InventoryItem "ROLE_WORKSPACE" $file.BaseName $file.DirectoryName $relative
        }
    }
}

$categoryCounts = @{}
foreach ($item in $items) {
    if (-not $categoryCounts.ContainsKey($item.category)) { $categoryCounts[$item.category] = 0 }
    $categoryCounts[$item.category]++
}
$findings.Add([ordered]@{ findingId = "M02-FND-RUNTIME-001"; severity = "P1"; code = "RUNTIME_DISCOVERY_UNVERIFIED"; subjectId = "inventory"; category = "DISCOVERY"; status = "OPEN"; confidence = "CONFIRMED"; evidence = "Static source discovery does not prove deployed runtime mappings or enforcement"; roadmapModule = "Module 03" })
$findings.Add([ordered]@{ findingId = "M02-FND-DYNAMIC-001"; severity = "P2"; code = "DYNAMIC_AUTHORIZATION_PATTERNS"; subjectId = "inventory"; category = "DISCOVERY"; status = "OPEN"; confidence = "SUSPECTED"; evidence = "Text-assisted scan cannot fully resolve reflection, generated routes, or runtime policy"; roadmapModule = "Module 02" })

[ordered]@{
    schemaVersion = "2.0"
    applicationId = "hyrrapp"
    owningService = "core-backend"
    buildId = "controlled-source-scan"
    repositoryCommit = $RepositoryCommit
    discoveryToolVersion = "M02-1.0"
    runtimeProfile = "source-analysis"
    discoveryStatus = "PARTIAL"
    items = @($items)
    traceability = @($traceability)
    findings = @($findings)
    warnings = @(
        "This manifest covers controlled source and frontend artifact discovery only."
        "Runtime Spring mappings, compiled metadata, database state, Redis state, and deployed service routing require separate verified evidence."
        "Text matching is supplementary and may contain false positives and false negatives."
        "The manifest is inventory metadata and cannot modify roles, permissions, assignments, or authorization decisions."
    )
} | ConvertTo-Json -Depth 8
