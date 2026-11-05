<#
.SYNOPSIS
    HirrApp Repository Structural Validation Wrapper

.DESCRIPTION
    Validates folder structures against the strict 5-file maximum per folder rule.

.EXAMPLE
    .\scripts\validate-structure.ps1
    .\scripts\validate-structure.ps1 --json
    .\scripts\validate-structure.ps1 --strict
#>
python "$PSScriptRoot\audit\validate-structure.py" $args
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

