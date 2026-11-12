$ErrorActionPreference = 'Stop'
$nodeCommand = Get-Command node -ErrorAction SilentlyContinue
$pnpmCommand = Get-Command pnpm -ErrorAction SilentlyContinue
if (-not $nodeCommand -or -not $pnpmCommand) {
    throw 'Для запуска frontend установите Node.js 22.12+ и pnpm 11.25.0 и добавьте их в PATH.'
}
$nodeVersion = (& $nodeCommand.Source --version).TrimStart('v')
if ([version]$nodeVersion -lt [version]'22.12.0') {
    throw "Нужен Node.js 22.12 или новее. Найдена версия $nodeVersion."
}
Push-Location (Join-Path $PSScriptRoot '..\frontend')
try {
    & $pnpmCommand.Source install --frozen-lockfile
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось установить зависимости frontend.' }
    & $pnpmCommand.Source dev
    if ($LASTEXITCODE -ne 0) { throw "Frontend завершился с кодом $LASTEXITCODE." }
} finally { Pop-Location }
