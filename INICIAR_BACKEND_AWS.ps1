# Inicia SOMENTE o backend (JAR) com config de demo automatica, no primeiro plano.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = $PSScriptRoot
Set-Location $root
. (Join-Path $root 'CARREGAR_CONFIG_DEMO_AWS.ps1')
$jar = Join-Path $root 'BrunnoCar-backend.jar'
if (!(Test-Path -LiteralPath $jar)) { throw "Nao encontrei $jar" }
if (!(Get-Command java.exe -ErrorAction SilentlyContinue)) { throw 'Java nao encontrado no PATH.' }
Write-Host ''
Write-Host 'BRUNNO CAR — BACKEND (pressione Ctrl+C para parar)' -ForegroundColor Cyan
Write-Host 'API: http://127.0.0.1:8080/carro'
Write-Host 'Banco: brunno (as tabelas precisam existir; use INICIAR_DEMO_WINDOWS.bat para preparar a base).'
# Passagem explicita para o JAR quando o root MySQL local nao possui senha.
if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) {
    & java -jar $jar --spring.profiles.active=deploy --spring.datasource.password=
} else {
    & java -jar $jar --spring.profiles.active=deploy
}
if ($LASTEXITCODE -ne 0) { throw "O backend terminou com codigo $LASTEXITCODE." }
