# Inicia SOMENTE o microsservico de auditoria (JAR) com config de demo automatica.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = $PSScriptRoot
Set-Location $root
. (Join-Path $root 'CARREGAR_CONFIG_DEMO_AWS.ps1')
$jar = Join-Path $root 'BrunnoCar-auditoria.jar'
if (!(Test-Path -LiteralPath $jar)) { throw "Nao encontrei $jar" }
if (!(Get-Command java.exe -ErrorAction SilentlyContinue)) { throw 'Java nao encontrado no PATH.' }
Write-Host ''
Write-Host 'BRUNNO CAR — AUDITORIA (pressione Ctrl+C para parar)' -ForegroundColor Cyan
Write-Host 'Fila RabbitMQ: brunno, porta 5672. Banco: brunno, tabela log_operacao.'
Write-Host 'O broker RabbitMQ precisa estar ativo e suas credenciais corretas.'
if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) {
    & java -jar $jar --spring.datasource.password=
} else {
    & java -jar $jar
}
if ($LASTEXITCODE -ne 0) { throw "Auditoria terminou com codigo $LASTEXITCODE." }
