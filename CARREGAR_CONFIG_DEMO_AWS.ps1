# Le e gera configuracoes do ambiente de DEMONSTRACAO AWS/Windows.
# Dot-source por INICIAR_BACKEND_AWS.ps1 ou INICIAR_AUDITORIA_AWS.ps1.
# Nao instala software, nao altera banco e nao imprime segredos.
$rootConfig = $PSScriptRoot
$arquivoConfig = Join-Path $rootConfig '.env.demo.local'
if (!(Test-Path -LiteralPath $arquivoConfig)) {
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $bytes = New-Object byte[] 32
        $rng.GetBytes($bytes)
        $jwt = [Convert]::ToBase64String($bytes)
    } finally {
        $rng.Dispose()
    }
    $django = ([guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N'))
    $conteudo = @"
# SOMENTE DEMONSTRACAO EM LOCALHOST; editar se o professor usar outras credenciais.
SERVER=deploy
BACKEND_BIND_HOST=127.0.0.1
SERVER_PORT=8080
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=brunno
DB_USER=aluno
DB_PASSWORD='12345'
JWT_SECRET_BASE64='$jwt'
ADMIN_BOOTSTRAP_ENABLED=false
RABBITMQ_ENABLED=true
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=aluno
RABBITMQ_PASSWORD='12345'
RABBITMQ_QUEUE=brunno
RABBITMQ_RECEIVE_QUEUE=brunno
DJANGO_DEBUG=true
DJANGO_ALLOWED_HOSTS=127.0.0.1,localhost
DJANGO_SECRET_KEY='$django'
API_BASE_URL=http://127.0.0.1:8080
"@
    [IO.File]::WriteAllText($arquivoConfig, $conteudo, [Text.UTF8Encoding]::new($false))
    Write-Host '[Brunno Car] Configuracao de laboratorio criada no arquivo privado .env.demo.local.'
    Write-Host '[Brunno Car] MySQL aluno/12345; confirme as credenciais do RabbitMQ na VM.'
}
$linhas = Get-Content -LiteralPath $arquivoConfig
foreach ($linha in $linhas) {
    $item = $linha.Trim()
    if (!$item -or $item.StartsWith('#')) { continue }
    if ($item -notmatch '^([A-Z][A-Z0-9_]*)=(.*)$') {
        throw "Linha invalida no arquivo .env.demo.local. Corrija-a antes de iniciar."
    }
    $nome = $Matches[1]
    $valor = $Matches[2].Trim().Trim("'").Trim('"')
    [Environment]::SetEnvironmentVariable($nome, $valor, 'Process')
}
if ($env:DB_NAME -ne 'brunno') { throw 'Este atalho requer DB_NAME=brunno.' }
if (!$env:DB_USER) { throw 'DB_USER nao configurado.' }
if (!$env:JWT_SECRET_BASE64) { throw 'JWT_SECRET_BASE64 nao configurado.' }
