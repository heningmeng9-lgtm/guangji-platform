param(
    [string]$EnvFile = (Join-Path $PSScriptRoot '..\.env')
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $EnvFile -PathType Leaf)) {
    throw "Missing environment file: $EnvFile"
}

$values = @{}
foreach ($line in Get-Content -LiteralPath $EnvFile -Encoding UTF8) {
    if ($line -match '^([A-Z][A-Z0-9_]*)=(.*)$') {
        $values[$Matches[1]] = $Matches[2].Trim()
    }
}

function Require-Value([string]$Name) {
    if (-not $values.ContainsKey($Name) -or [string]::IsNullOrWhiteSpace($values[$Name]) -or $values[$Name] -match '^(?i:replace-with|change-me|example)') {
        throw "Missing required release setting: $Name"
    }
}

foreach ($name in @(
    'MYSQL_USER', 'MYSQL_PASSWORD', 'MYSQL_ROOT_PASSWORD',
    'MINIO_ROOT_USER', 'MINIO_ROOT_PASSWORD', 'AI_INTERNAL_TOKEN', 'QWEN_API_KEY',
    'ADMIN_BOOTSTRAP_ACCOUNT', 'ADMIN_BOOTSTRAP_PASSWORD', 'ADMIN_BOOTSTRAP_NICKNAME',
    'DEMO_UNLIMITED_PASSWORD'
)) { Require-Value $name }

if ($values.ContainsKey('MYSQL_DATABASE') -and $values['MYSQL_DATABASE'] -notmatch '^(?i:guangji)$') {
    throw 'Release MYSQL_DATABASE must be guangji.'
}
if ($values.ContainsKey('STORAGE_PROVIDER') -and $values['STORAGE_PROVIDER'] -notmatch '^(?i:s3)$') {
    throw 'Release storage must use S3/MinIO (STORAGE_PROVIDER=s3).'
}
if ($values.ContainsKey('IMAGE_RETENTION_DAYS') -and [int]$values['IMAGE_RETENTION_DAYS'] -lt 1) {
    throw 'IMAGE_RETENTION_DAYS must be a positive integer.'
}

Write-Output 'Release configuration preflight passed. No secrets were printed.'
