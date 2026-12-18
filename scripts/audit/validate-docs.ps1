<#
.SYNOPSIS
    HirrApp Automated Documentation Governance & Validation Script.

.DESCRIPTION
    Validates curated documentation under README.md and docs/ for:
    1. Broken internal Markdown links
    2. Unclosed or empty Mermaid diagram blocks
    3. Invalid PlantUML (@startuml/@enduml) pairing
    4. Secret/credential pattern leakage
    5. Five-file subfolder limit on curated documentation directories
#>
$ErrorActionPreference = 'Stop'

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$curatedDirs = @(
    'docs\architecture',
    'docs\compliance',
    'docs\deployment',
    'docs\engineering',
    'docs\operations',
    'docs\open-source',
    'docs\quality',
    'docs\recruitment',
    'docs\requirements',
    'docs\security',
    'docs\standards'
)

$mdFiles = @()
$mdFiles += Get-Item (Join-Path $repoRoot 'README.md')
$mdFiles += Get-Item (Join-Path $repoRoot 'docs\README.md')
$mdFiles += Get-Item (Join-Path $repoRoot 'docs\glossary.md')
$mdFiles += Get-Item (Join-Path $repoRoot 'docs\audits\README.md')
foreach ($relDir in $curatedDirs) {
    $full = Join-Path $repoRoot $relDir
    if (Test-Path $full) {
        $mdFiles += Get-ChildItem -Path $full -Recurse -File -Filter '*.md'
    }
}

$errors = New-Object System.Collections.Generic.List[string]

foreach ($file in $mdFiles) {
    $relPath = $file.FullName.Substring($repoRoot.Length + 1).Replace('\', '/')
    $content = Get-Content -Raw -Path $file.FullName -Encoding UTF8

    # 1. Broken internal Markdown links
    $linkMatches = [regex]::Matches($content, '\[[^\]]+\]\(([^)#\s]+)')
    foreach ($m in $linkMatches) {
        $target = $m.Groups[1].Value
        if ($target -match '^(https?:|mailto:|conversation://|file://)') { continue }
        $resolved = Join-Path $file.DirectoryName $target
        if (-not (Test-Path $resolved)) {
            $errors.Add("BROKEN LINK: $relPath -> $target")
        }
    }

    # 2. Mermaid fenced block validation
    $lines = $content -split "`r?`n"
    $inMermaid = $false
    $mermaidBodyLines = 0
    for ($i = 0; $i -lt $lines.Count; $i++) {
        $trim = $lines[$i].Trim()
        if (-not $inMermaid -and $trim -eq '```mermaid') {
            $inMermaid = $true
            $mermaidBodyLines = 0
        } elseif ($inMermaid -and $trim -eq '```') {
            if ($mermaidBodyLines -eq 0) {
                $errors.Add("EMPTY MERMAID BLOCK: $relPath line $($i + 1)")
            }
            $inMermaid = $false
        } elseif ($inMermaid -and $trim -ne '') {
            $mermaidBodyLines++
        }
    }
    if ($inMermaid) {
        $errors.Add("UNCLOSED MERMAID BLOCK: $relPath")
    }

    # 3. Secret hygiene & API route exposure check
    if ($content -match '-----BEGIN (?:RSA |EC |DSA |OPENSSH )?PRIVATE KEY-----|AKIA[0-9A-Z]{16}|(?:ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{36}') {
        $errors.Add("SECRET PATTERN DETECTED: $relPath")
    }
    if ($relPath -like 'docs/*' -and $content -match '/api/') {
        $errors.Add("EXPOSED API ROUTE: $relPath")
    }
}

# 4. PlantUML syntax pairing check
$pumlFiles = Get-ChildItem -Path (Join-Path $repoRoot 'docs\architecture') -Recurse -File -Filter '*.puml'
foreach ($puml in $pumlFiles) {
    $relPath = $puml.FullName.Substring($repoRoot.Length + 1).Replace('\', '/')
    $text = Get-Content -Raw -Path $puml.FullName -Encoding UTF8
    if ($text -notmatch '@startuml' -or $text -notmatch '@enduml') {
        $errors.Add("INVALID PLANTUML: $relPath missing @startuml/@enduml")
    }
}

# 5. Subfolder <= 5 direct files check on curated directories
$fiveFileDirs = @(
    'docs\architecture\diagrams',
    'docs\compliance',
    'docs\deployment',
    'docs\engineering',
    'docs\engineering\adrs',
    'docs\operations',
    'docs\open-source',
    'docs\quality',
    'docs\requirements',
    'docs\security',
    'docs\standards'
)
foreach ($relDir in $fiveFileDirs) {
    $full = Join-Path $repoRoot $relDir
    if (Test-Path $full) {
        $count = (Get-ChildItem -Path $full -File).Count
        if ($count -gt 5) {
            $errors.Add("SUBFOLDER FILE LIMIT (>5): $relDir has $count direct files")
        }
    }
}

Write-Host "Validated $($mdFiles.Count) curated Markdown files and $($pumlFiles.Count) PlantUML files."
if ($errors.Count -gt 0) {
    Write-Host "FAILED with $($errors.Count) error(s):"
    $errors | ForEach-Object { Write-Host "  - $_" }
    exit 1
}

Write-Host "SUCCESS: Zero documentation errors found."
exit 0
