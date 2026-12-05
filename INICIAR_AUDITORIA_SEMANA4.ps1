# Inicia APENAS o microsservico independente usando deploy/.env.local ignorado pelo Git.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $raiz
$arquivo = Join-Path $raiz 'deploy/.env.local'
if (!(Test-Path $arquivo)) { throw 'deploy/.env.local nao encontrado. Configure-o localmente.' }
foreach ($linha in [System.IO.File]::ReadAllLines($arquivo)) {
    $linha = $linha.Trim()
    if (!$linha -or $linha.StartsWith('#')) { continue }
    if ($linha -notmatch '^([A-Z][A-Z0-9_]*)=(.*)$') { throw 'Linha invalida em deploy/.env.local' }
    [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
}
foreach ($nome in @('DB_USER','DB_PASSWORD','DB_NAME','RABBITMQ_USER','RABBITMQ_PASSWORD','RABBITMQ_RECEIVE_QUEUE')) {
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($nome, 'Process'))) {
        throw "Configuracao faltante: $nome"
    }
}
$jar = Join-Path $raiz 'target/deploy-brunno-car/BrunnoCar-auditoria.jar'
if (!(Test-Path $jar)) { throw 'JAR de auditoria nao encontrado. Execute GERAR_AUDITORIA_JAR.ps1.' }
Write-Host "Iniciando microsservico de auditoria (MySQL $env:DB_NAME, fila $env:RABBITMQ_RECEIVE_QUEUE)." -ForegroundColor Cyan
Write-Host 'Credenciais nao serao exibidas.'
& java -jar $jar
if ($LASTEXITCODE -ne 0) { throw "O microsservico encerrou com codigo $LASTEXITCODE" }
