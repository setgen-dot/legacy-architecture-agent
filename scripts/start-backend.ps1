param([switch]$OpenAI)
$ErrorActionPreference = 'Stop'
if (-not $env:JAVA_HOME) {
    $installed = Get-ChildItem -LiteralPath 'C:\Program Files\Java' -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -like 'jdk-*' } | Sort-Object Name -Descending | Select-Object -First 1
    if ($installed) { $env:JAVA_HOME = $installed.FullName }
}
if ($OpenAI) {
    if (-not $env:OPENAI_API_KEY) { throw 'Set OPENAI_API_KEY in the current session first.' }
    $env:LLM_PROVIDER = 'openai'
}
Push-Location (Join-Path $PSScriptRoot '..\backend')
try {
    & .\mvnw.cmd spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw "Backend exited with code $LASTEXITCODE" }
} finally { Pop-Location }
