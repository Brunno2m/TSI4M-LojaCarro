# Gera apenas o JAR do microsservico; nao acessa MySQL nem RabbitMQ.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $raiz
$mvn = Join-Path $raiz 'mvnw.cmd'
$pom = Join-Path $raiz 'auditoria-service/pom.xml'
if (!(Test-Path $mvn) -or !(Test-Path $pom)) { throw 'Arquivos do projeto ou Maven Wrapper nao encontrados.' }
& $mvn -f $pom clean package
if ($LASTEXITCODE -ne 0) { throw "Build do microsservico falhou: $LASTEXITCODE" }
$origem = Join-Path $raiz 'auditoria-service/target/brunno-car-auditoria-1.0.0.jar'
if (!(Test-Path $origem)) { throw 'JAR do microsservico nao encontrado apos o build.' }
$destino = Join-Path $raiz 'target/deploy-brunno-car'
New-Item -ItemType Directory -Force -Path $destino | Out-Null
Copy-Item -LiteralPath $origem -Destination (Join-Path $destino 'BrunnoCar-auditoria.jar') -Force
Write-Host "Gerado: $destino/BrunnoCar-auditoria.jar" -ForegroundColor Green
