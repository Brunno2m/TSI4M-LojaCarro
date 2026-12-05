# Medicao combinada: 1) suite normal sem broker, 2) produtor e consumidor simulados.
# A segunda fase nunca abre conexao com o servidor do professor: construcao de
# ConnectionFactory e interceptada por Mockito no teste.
# Executar na raiz do projeto TSI4M-LojaCarro, em PowerShell, com JDK 17.
$ErrorActionPreference = 'Stop'
$antigas = @{}
$nomes = @('RABBITMQ_ENABLED', 'RABBITMQ_USER', 'RABBITMQ_PASSWORD',
           'RABBITMQ_HOST', 'RABBITMQ_RECEIVE_QUEUE', 'RABBITMQ_REPLY_QUEUE',
           'RABBITMQ_CHALLENGE_TOKEN')
foreach ($nome in $nomes) {
    $antigas[$nome] = [Environment]::GetEnvironmentVariable($nome, 'Process')
}

function ExecutarMaven([string[]] $parametros) {
    & .\mvnw.cmd @parametros
    if ($LASTEXITCODE -ne 0) {
        throw "Maven falhou (codigo $LASTEXITCODE). Verifique o nome do teste e a saida do terminal."
    }
}

try {
    Write-Host '[1/3] Testes normais + JaCoCo, sem broker externo...' -ForegroundColor Cyan
    $env:RABBITMQ_ENABLED = 'false'
    # A primeira etapa recria target/jacoco.exec do zero.
    ExecutarMaven @('-B', 'clean', 'org.jacoco:jacoco-maven-plugin:0.8.13:prepare-agent', 'test')

    Write-Host '[2/3] Mensageria HABILITADA com ConnectionFactory 100% simulada...' -ForegroundColor Cyan
    $env:RABBITMQ_ENABLED = 'true'
    $env:RABBITMQ_HOST = 'localhost'
    $env:RABBITMQ_USER = 'usuario-unitario-nao-real'
    $env:RABBITMQ_PASSWORD = 'senha-unitaria-nao-real'
    $env:RABBITMQ_RECEIVE_QUEUE = 'fila-cobertura-local'
    $env:RABBITMQ_REPLY_QUEUE = 'fila-resposta-teste'
    $env:RABBITMQ_CHALLENGE_TOKEN = 'token-exclusivo-simulacao'
    # -Dtest garante que nesta fase so rode o teste que intercepta o broker.
    # jacoco.append=true combina os dois processos sem limpar o arquivo exec.
    ExecutarMaven @('-B', '-Dtest=MensageriaBrokerSimuladoTest', '-Djacoco.append=true',
                    'org.jacoco:jacoco-maven-plugin:0.8.13:prepare-agent',
                    'test', 'org.jacoco:jacoco-maven-plugin:0.8.13:report')

    Write-Host '[3/3] Calculando percentuais do relatorio consolidado...' -ForegroundColor Cyan
    $csv = Join-Path $PSScriptRoot 'target\site\jacoco\jacoco.csv'
    if (!(Test-Path $csv)) { throw 'JaCoCo nao criou jacoco.csv. Verifique target/site/jacoco.' }
    $rows = Import-Csv $csv
    $stats = @{}
    foreach ($par in @('INSTRUCTION', 'LINE', 'BRANCH', 'METHOD', 'CLASS')) {
        $stats[$par] = @{ Coberto = 0; Perdido = 0 }
        foreach ($row in $rows) {
            $stats[$par].Coberto += [int]($row."${par}_COVERED")
            $stats[$par].Perdido += [int]($row."${par}_MISSED")
        }
    }
    foreach ($par in @('INSTRUCTION', 'LINE', 'BRANCH', 'METHOD', 'CLASS')) {
        $total = $stats[$par].Coberto + $stats[$par].Perdido
        $percentual = if ($total -eq 0) { 100.0 } else { 100.0 * $stats[$par].Coberto / $total }
        $nome = switch ($par) {
            'INSTRUCTION' { 'Instrucoes' }
            'LINE' { 'Linhas' }
            'BRANCH' { 'Ramificacoes' }
            'METHOD' { 'Metodos' }
            'CLASS' { 'Classes' }
        }
        Write-Host ('{0,-15}: {1:N2}% ({2}/{3})' -f $nome, $percentual, $stats[$par].Coberto, $total)
        if ($par -eq 'LINE') { $coberturaLinhas = $percentual }
    }
    Write-Host 'HTML: target/site/jacoco/index.html'
    if ($coberturaLinhas -gt 85.0) {
        Write-Host 'META > 85% DE LINHAS: ATINGIDA' -ForegroundColor Green
    } else {
        Write-Host 'META > 85% DE LINHAS: AINDA NAO ATINGIDA. Veja as classes vermelhas no HTML.' -ForegroundColor Yellow
    }
}
finally {
    foreach ($nome in $nomes) {
        [Environment]::SetEnvironmentVariable($nome, $antigas[$nome], 'Process')
    }
}
