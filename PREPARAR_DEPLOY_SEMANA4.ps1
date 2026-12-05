# Prepara dois artefatos para a Semana 4: backend JAR e frontend ZIP.
# Uso: powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
# Nao sobe arquivos a AWS, nao altera o MySQL e nao armazena senhas.
param([string] $NomeBanco = "brunno")
$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $raiz
if ($NomeBanco -notmatch '^[a-z][a-z0-9_]{0,50}$') {
    throw "Nome de banco invalido. Use somente letras minusculas, numeros e _"
}
$pomPath = Join-Path $raiz 'pom.xml'
$sqlPath = Join-Path $raiz 'database\schema_carros_trabalho_final.sql'
$deployConfig = Join-Path $raiz 'src\main\resources\application-deploy.properties'
if (!(Test-Path $pomPath) -or !(Test-Path $sqlPath) -or !(Test-Path $deployConfig)) {
    throw "Extraia o kit na raiz do repositorio antes de executar o script."
}

# O projeto original usa WAR; o professor exige JAR. Mantemos backup fora do repositorio.
$pom = [System.IO.File]::ReadAllText($pomPath)
if ($pom.Contains('<packaging>war</packaging>')) {
    $backup = Join-Path ([System.IO.Path]::GetTempPath()) ('pom-LojaCarro-antes-deploy-' + [guid]::NewGuid().ToString('N') + '.xml')
    [System.IO.File]::Copy($pomPath, $backup)
    $pom = $pom.Replace('<packaging>war</packaging>', '<packaging>jar</packaging>')
    [System.IO.File]::WriteAllText($pomPath, $pom, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "POM alterado para JAR. Copia de seguranca em: $backup"
} elseif (!$pom.Contains('<packaging>jar</packaging>')) {
    throw "Nao encontrei <packaging>war</packaging> nem <packaging>jar</packaging> no POM."
}

# A compilacao executa os testes existentes. Para evitar testes com broker real,
# habilite a configuracao de testes local usada no projeto.
$env:RABBITMQ_ENABLED = 'false'
Write-Host 'Executando testes e gerando o executavel Spring Boot...'
& (Join-Path $raiz 'mvnw.cmd') clean package
if ($LASTEXITCODE -ne 0) {
    throw "Falha no Maven (codigo $LASTEXITCODE). Corrija os testes antes de entregar."
}

$destino = Join-Path $raiz 'target\deploy-brunno-car'
New-Item -ItemType Directory -Force -Path $destino | Out-Null
$jars = @(Get-ChildItem (Join-Path $raiz 'target') -Filter '*.jar' -File |
    Where-Object { $_.Name -notlike 'original-*' -and $_.Name -notlike '*.original' })
if ($jars.Count -ne 1) { throw "Esperava 1 JAR executavel em target/, encontrei $($jars.Count)" }
Copy-Item $jars[0].FullName (Join-Path $destino 'BrunnoCar-backend.jar') -Force

# Ajusta apenas os comandos CREATE DATABASE / USE, sem editar o SQL original.
$sql = [System.IO.File]::ReadAllText($sqlPath)
if (!$sql.Contains('CREATE DATABASE IF NOT EXISTS carros') -or !$sql.Contains('USE carros;')) {
    throw 'O SQL original nao tem os comandos esperados; revise manualmente.'
}
$sql = $sql.Replace('CREATE DATABASE IF NOT EXISTS carros', ('CREATE DATABASE IF NOT EXISTS ' + $NomeBanco))
$sql = $sql.Replace('USE carros;', ('USE ' + $NomeBanco + ';'))
[System.IO.File]::WriteAllText((Join-Path $destino "schema_${NomeBanco}.sql"), $sql,
    (New-Object System.Text.UTF8Encoding($false)))

# Empacota apenas o codigo Django e suas dependencias declaradas.
$estagio = Join-Path $destino 'frontend-staging'
if (Test-Path $estagio) { Remove-Item -Recurse -Force $estagio }
New-Item -ItemType Directory -Force -Path $estagio | Out-Null
foreach ($pasta in @('catalogo', 'config')) {
    $origem = Join-Path (Join-Path $raiz 'frontend') $pasta
    if (!(Test-Path $origem)) { throw "Pasta ausente: $origem" }
    $alvo = Join-Path $estagio $pasta
    & robocopy $origem $alvo /E /XD '__pycache__' '.venv' /XF '*.pyc' '*.pyo' | Out-Null
    if ($LASTEXITCODE -gt 7) { throw "Falha ao copiar frontend/${pasta}: robocopy $LASTEXITCODE" }
}
foreach ($arquivo in @('manage.py','requirements.txt')) {
    Copy-Item (Join-Path (Join-Path $raiz 'frontend') $arquivo) (Join-Path $estagio $arquivo)
}
$frontendReadme = Join-Path $raiz 'frontend\README.md'
if (Test-Path $frontendReadme) { Copy-Item $frontendReadme (Join-Path $estagio 'README.md') }
$zipPath = Join-Path $destino 'BrunnoCar-frontend.zip'
if (Test-Path $zipPath) { Remove-Item $zipPath }
Compress-Archive -Path (Join-Path $estagio '*') -DestinationPath $zipPath -CompressionLevel Optimal
Remove-Item -Recurse -Force $estagio

Write-Host ''
Write-Host 'PACOTE DE ENTREGA PREPARADO:' -ForegroundColor Green
Write-Host (Join-Path $destino 'BrunnoCar-backend.jar')
Write-Host $zipPath
Write-Host (Join-Path $destino "schema_${NomeBanco}.sql")
Write-Host ''
Write-Host 'NAO publique as senhas nem os arquivos de sessao. O deploy AWS nao foi realizado.'
