# Empacotamento no Windows (apos gerar JARs e ZIP Django).
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = $PSScriptRoot
$origem = Join-Path $root 'target\deploy-brunno-car'
$destino = Join-Path $root 'target\BrunnoCar_DEMO_AWS'
$zip = Join-Path $root 'BrunnoCar_EXECUTAR_AWS.zip'
$binarios = @('BrunnoCar-backend.jar','BrunnoCar-auditoria.jar','BrunnoCar-frontend.zip','schema_brunno.sql')
$iniciadores = @('INICIAR_DEMO_WINDOWS.bat','INICIAR_DEMO_WINDOWS.ps1','PARAR_DEMO_WINDOWS.bat','PARAR_DEMO_WINDOWS.ps1','CARREGAR_CONFIG_DEMO_AWS.ps1','INICIAR_BACKEND_AWS.bat','INICIAR_BACKEND_AWS.ps1','INICIAR_AUDITORIA_AWS.bat','INICIAR_AUDITORIA_AWS.ps1','INICIAR_DEMO_LINUX.sh','PARAR_DEMO_LINUX.sh','README_EXECUCAO_RAPIDA.md')
foreach ($nome in $binarios) {
  if (!(Test-Path (Join-Path $origem $nome))) { throw "Artefato ausente: $nome. Execute PREPARAR_DEPLOY_SEMANA4.ps1 e GERAR_AUDITORIA_JAR.ps1 primeiro." }
}
foreach ($nome in $iniciadores) {
  if (!(Test-Path (Join-Path $root $nome))) { throw "Script ausente: $nome. Execute git pull origin TrabalhoFinal." }
}
if (Test-Path $destino) { Remove-Item -LiteralPath $destino -Recurse -Force }
New-Item -ItemType Directory -Force -Path $destino | Out-Null
foreach ($nome in $binarios) { Copy-Item (Join-Path $origem $nome) $destino }
foreach ($nome in $iniciadores) { Copy-Item (Join-Path $root $nome) $destino }
if (Test-Path $zip) { Remove-Item $zip -Force }
Compress-Archive -Path (Join-Path $destino '*') -DestinationPath $zip -CompressionLevel Optimal
Write-Host 'PACOTE CRIADO:' -ForegroundColor Green
Write-Host $zip
Write-Host 'Na VM: extraia e execute INICIAR_DEMO_WINDOWS.bat ou bash INICIAR_DEMO_LINUX.sh.'
Write-Host 'Atalhos: INICIAR_DEMO_WINDOWS.bat (tudo), INICIAR_BACKEND_AWS.bat e INICIAR_AUDITORIA_AWS.bat (JARs isolados).'
Write-Host 'Pre-requisitos: Java, Python, cliente MySQL, MySQL e RabbitMQ (para auditoria).'
