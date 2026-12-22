$script:SecretNames = @('USER_DB_PASSWORD', 'CREDENTIAL_DB_PASSWORD', 'MONITORING_DB_PASSWORD', 'SUPPORT_DB_PASSWORD', 'SYNC_BROKER_PASSWORD', 'DATA_BROKER_PASSWORD', 'JWT_SECRET', 'INTERNAL_API_KEY', 'ADMIN_PASSWORD')

function Initialize-Secrets {
    New-Item -ItemType Directory -Force -Path .secrets | Out-Null
    $directory = (Resolve-Path .secrets).Path
    $encoding = New-Object System.Text.UTF8Encoding($false)
    $combined = ''
    foreach ($name in $script:SecretNames) {
        $value = [Environment]::GetEnvironmentVariable($name, 'Process')
        if ([string]::IsNullOrEmpty($value)) { throw "$name is empty. Configure backend/.env before deployment." }
        [System.IO.File]::WriteAllText((Join-Path $directory $name), $value, $encoding)
        $combined += $value
    }
    $sha = [System.Security.Cryptography.SHA256]::Create()
    $bytes = $sha.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($combined))
    $env:SECRETS_TAG = ([BitConverter]::ToString($bytes) -replace '-', '').Substring(0, 12).ToLower()
}
