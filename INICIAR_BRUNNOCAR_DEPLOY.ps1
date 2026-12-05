# Inicia o JAR com as credenciais locais de deploy, sem digitacao repetida.
# Usa SOMENTE deploy/.env.local; arquivo ignorado pelo Git.
param(
    [string]$ConfigPath = 'deploy/.env.local',
    [string]$JarPath = 'target/deploy-brunno-car/BrunnoCar-backend.jar'
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $raiz

$config = Join-Path $raiz $ConfigPath
if (!(Test-Path -LiteralPath $config)) { throw "Arquivo nao encontrado: $config" }

foreach ($linha in [System.IO.File]::ReadAllLines($config)) {
    $linha = $linha.Trim()
    if (!$linha -or $linha.StartsWith('#')) { continue }
    if ($linha -notmatch '^([A-Z][A-Z0-9_]*)=(.*)$') {
        throw 'Formato invalido em deploy/.env.local. Use NOME=valor.'
    }
    $variavel = $Matches[1]
    $valor = $Matches[2]
    [Environment]::SetEnvironmentVariable($variavel, $valor, 'Process')
}

foreach ($nome in @('DB_USER','DB_PASSWORD','DB_NAME','JWT_SECRET_BASE64')) {
    $valor = [Environment]::GetEnvironmentVariable($nome, 'Process')
    if ([string]::IsNullOrWhiteSpace($valor)) { throw "Faltou configurar $nome." }
}
if ($env:RABBITMQ_ENABLED -eq 'true') {
    foreach ($nome in @('RABBITMQ_USER','RABBITMQ_PASSWORD','RABBITMQ_QUEUE','RABBITMQ_RECEIVE_QUEUE')) {
        $valor = [Environment]::GetEnvironmentVariable($nome, 'Process')
        if ([string]::IsNullOrWhiteSpace($valor)) { throw "Faltou configurar $nome." }
    }
}

$jar = Join-Path $raiz $JarPath
if (!(Test-Path -LiteralPath $jar)) {
    throw "JAR ausente: $jar. Execute primeiro PREPARAR_DEPLOY_SEMANA4.ps1"
}
Write-Host 'Brunno Car: perfil deploy, banco brunno, RabbitMQ localhost.' -ForegroundColor Cyan
Write-Host 'Nenhuma senha sera impressa no console.'
& java -jar $jar --spring.profiles.active=deploy
if ($LASTEXITCODE -ne 0) { throw "Backend encerrou com codigo $LASTEXITCODE" }
