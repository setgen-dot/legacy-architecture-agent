#requires -Version 5.1
<#
.SYNOPSIS
Validates an OpenAI key, saves backend settings and restarts Docker Compose.
.DESCRIPTION
Makes one small, billable Chat Completions request with a forced tool call.
Enter the key at the hidden prompt; never pass a plaintext key in the command.
Use -NoStart to validate/save settings without accessing Docker.
#>
[CmdletBinding()]
param(
    [ValidatePattern('^[a-zA-Z0-9._/-]+$')]
    [string]$Model = 'gpt-5.4-mini',
    [Security.SecureString]$ApiKey,
    [switch]$NoStart
)

$ErrorActionPreference = 'Stop'
$projectPath = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$envPath = Join-Path $projectPath '.env'
$baseUrl = 'https://api.openai.com/v1'
$dockerPath = $null

if (-not $NoStart) {
    $dockerCommand = Get-Command docker.exe -ErrorAction SilentlyContinue
    if ($dockerCommand) { $dockerPath = $dockerCommand.Source }
    else {
        $dockerPath = Join-Path $env:LOCALAPPDATA 'Programs\DockerDesktop\resources\bin\docker.exe'
        if (-not (Test-Path -LiteralPath $dockerPath)) { throw 'Docker CLI not found. Start Docker Desktop or use -NoStart.' }
    }
    try {
        $null = & $dockerPath info --format '{{.ServerVersion}}' 2>$null
        if ($LASTEXITCODE -ne 0) { throw 'Docker unavailable' }
    } catch { throw 'Docker Engine is unavailable. Start Docker Desktop and retry.' }
}

if ($null -eq $ApiKey) { $ApiKey = Read-Host 'OpenAI API key (hidden input)' -AsSecureString }
$keyPointer = [IntPtr]::Zero
$plainKey = $null
$headers = $null
try {
    $keyPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($ApiKey)
    $plainKey = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($keyPointer).Trim()
    if ($plainKey -notmatch '^[a-zA-Z0-9_-]{20,}$') { throw 'The key is empty or contains unexpected characters. Paste an OpenAI API key.' }

    Write-Host ('Checking access to ' + $Model + ' with one small API request...')
    $headers = @{ Authorization = 'Bearer ' + $plainKey }
    $body = @{
        model = $Model
        messages = @(@{ role = 'user'; content = 'Call connection_check with ok=true.' })
        max_completion_tokens = 128
        parallel_tool_calls = $false
        tools = @(@{
            type = 'function'
            function = @{
                name = 'connection_check'
                description = 'Confirm that function calling is available.'
                strict = $true
                parameters = @{
                    type = 'object'
                    properties = @{ ok = @{ type = 'boolean' } }
                    required = @('ok')
                    additionalProperties = $false
                }
            }
        })
        tool_choice = @{ type = 'function'; function = @{ name = 'connection_check' } }
    } | ConvertTo-Json -Depth 12 -Compress

    # Windows PowerShell 5.1 may otherwise negotiate an obsolete TLS version.
    $previousTls = [Net.ServicePointManager]::SecurityProtocol
    try {
        [Net.ServicePointManager]::SecurityProtocol = $previousTls -bor [Net.SecurityProtocolType]::Tls12
        try {
            $response = Invoke-RestMethod -Method Post -Uri ($baseUrl + '/chat/completions') `
                -Headers $headers -ContentType 'application/json' -Body $body -TimeoutSec 60
        } catch {
            # Never print the raw exception, request headers or provider response body.
            $requestFailure = $_
            $status = 0
            if ($requestFailure.Exception.Response) { $status = [int]$requestFailure.Exception.Response.StatusCode }
            switch ($status) {
                401 { throw 'OpenAI HTTP 401: invalid or revoked API key. Settings were not changed.' }
                403 { throw 'OpenAI HTTP 403: check project permissions, model access and supported regions. Settings were not changed.' }
                404 { throw ('OpenAI HTTP 404: model is not available: ' + $Model + '. Settings were not changed.') }
                429 {
                    # Inspect structured codes only; never echo a provider message or unknown code.
                    $providerCode = ''
                    $providerType = ''
                    try {
                        $errorJson = $requestFailure.ErrorDetails.Message
                        if ([string]::IsNullOrWhiteSpace($errorJson) -and $requestFailure.Exception.Response) {
                            if ($requestFailure.Exception.Response.Content) {
                                $errorJson = $requestFailure.Exception.Response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
                            } else {
                                $reader = [IO.StreamReader]::new($requestFailure.Exception.Response.GetResponseStream())
                                try { $errorJson = $reader.ReadToEnd() } finally { $reader.Dispose() }
                            }
                        }
                        $providerError = ($errorJson | ConvertFrom-Json).error
                        $providerCode = [string]$providerError.code
                        $providerType = [string]$providerError.type
                    } catch { } # Keep a safe generic explanation if the response cannot be decoded.
                    $reason = switch ($providerCode) {
                        'credit_balance_exhausted' { 'credit_balance_exhausted: no prepaid API credits remain. Check OpenAI Platform Billing.' }
                        'organization_spend_limit_exceeded' { 'organization_spend_limit_exceeded: organization spending limit reached. Check organization limits.' }
                        'project_spend_limit_exceeded' { 'project_spend_limit_exceeded: project spending limit reached. Check the limits of the project that owns this key.' }
                        'organization_usage_limit_exceeded' { 'organization_usage_limit_exceeded: OpenAI-assigned organization usage limit reached. Request a higher approved limit.' }
                        'insufficient_quota' { 'insufficient_quota: API quota is unavailable. Check API credits and spending limits in OpenAI Platform.' }
                        'rate_limit_exceeded' { 'rate_limit_exceeded: temporary request/token rate limit. Wait according to Retry-After, then retry.' }
                        'slow_down' { 'slow_down: request rate increased too quickly. Wait according to Retry-After and reduce request frequency.' }
                        default {
                            if ($providerType -eq 'insufficient_quota') {
                                'insufficient_quota: API quota is unavailable. Check API credits and spending limits in OpenAI Platform.'
                            } elseif ($providerType -eq 'rate_limit_error') {
                                'Temporary request/token rate limit. Wait according to Retry-After, then retry.'
                            } else { 'Check API credits, spending limits and rate limits in OpenAI Platform.' }
                        }
                    }
                    throw ('OpenAI HTTP 429: ' + $reason + ' Settings were not changed.')
                }
                0   { throw 'Cannot reach OpenAI: check the network and timeout. Settings were not changed.' }
                default { throw ('OpenAI HTTP ' + $status + '. Settings were not changed.') }
            }
        }
    } finally { [Net.ServicePointManager]::SecurityProtocol = $previousTls }

    $calls = @($response.choices[0].message.tool_calls)
    if ($calls.Count -ne 1 -or $calls[0].function.name -ne 'connection_check') {
        throw 'The model did not return the requested function call. Settings were not changed.'
    }
    try { $arguments = $calls[0].function.arguments | ConvertFrom-Json }
    catch { throw 'The model returned invalid function arguments. Settings were not changed.' }
    if ($arguments.ok -ne $true) { throw 'The connection check failed. Settings were not changed.' }
    Write-Host ('OpenAI check passed. Input/output tokens: ' + $response.usage.prompt_tokens + '/' + $response.usage.completion_tokens)

    $settings = [ordered]@{
        LLM_PROVIDER = 'openai'
        LLM_MODEL = $Model
        OPENAI_API_KEY = $plainKey
        LLM_BASE_URL = $baseUrl
    }
    # Preserve database passwords, ports and unrelated entries. Replace duplicate LLM entries.
    $lines = [Collections.Generic.List[string]]::new()
    if (Test-Path -LiteralPath $envPath) {
        foreach ($line in [IO.File]::ReadAllLines($envPath)) {
            if ($line -notmatch '^\s*(?:export\s+)?(?:LLM_PROVIDER|LLM_MODEL|OPENAI_API_KEY|LLM_BASE_URL)\s*=') {
                $lines.Add($line)
            }
        }
    }
    foreach ($name in $settings.Keys) { $lines.Add($name + '=' + $settings[$name]) }
    [IO.File]::WriteAllLines($envPath, $lines, [Text.UTF8Encoding]::new($false))
    Write-Host 'Saved backend settings in the project .env (excluded from Git).'

    if ($NoStart) {
        Write-Host 'Docker was not restarted. Run: docker compose up -d --wait backend frontend'
        return
    }

    # Shell variables override Compose .env; set these explicitly only for this invocation.
    $previousEnvironment = @{}
    foreach ($name in $settings.Keys) {
        $previousEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
        [Environment]::SetEnvironmentVariable($name, $settings[$name], 'Process')
    }
    try {
        & $dockerPath compose --project-directory $projectPath --env-file $envPath `
            -f (Join-Path $projectPath 'compose.yml') up -d --wait --wait-timeout 240 backend
        if ($LASTEXITCODE -ne 0) { throw 'Docker Compose failed. Settings are saved; check docker compose ps and retry.' }
        # Nginx resolves backend at startup; refresh it after the backend container changes.
        & $dockerPath compose --project-directory $projectPath --env-file $envPath `
            -f (Join-Path $projectPath 'compose.yml') up -d --no-deps --force-recreate --wait --wait-timeout 60 frontend
        if ($LASTEXITCODE -ne 0) { throw 'Frontend restart failed. Settings are saved; check docker compose ps and retry.' }
        $port = [Environment]::GetEnvironmentVariable('BACKEND_PORT', 'Process')
        if ([string]::IsNullOrWhiteSpace($port)) {
            $port = '8080'
            foreach ($line in $lines) {
                if ($line -match '^\s*BACKEND_PORT\s*=\s*["'']?(\d+)["'']?\s*(?:#.*)?$') { $port = $Matches[1] }
            }
        }
        $info = Invoke-RestMethod -Uri ('http://127.0.0.1:' + $port + '/api/v1/info') -TimeoutSec 15
        if ($info.provider -ne 'openai' -or $info.model -ne $Model) {
            throw 'Backend did not confirm the selected provider/model. Check its configuration.'
        }
        Write-Host ('Backend is ready: ' + $info.provider + ' / ' + $info.model)
        Write-Host 'Start a NEW analysis in the application. Existing demo runs keep their original results.'
    } finally {
        foreach ($name in $settings.Keys) { [Environment]::SetEnvironmentVariable($name, $previousEnvironment[$name], 'Process') }
    }
} finally {
    if ($keyPointer -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($keyPointer) }
    if ($headers) { $headers.Clear() }
    if ($settings) { $settings.Clear() }
    $plainKey = $null
}
