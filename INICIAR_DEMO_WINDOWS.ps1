# Brunno Car: iniciador local da VM Windows.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$root = $PSScriptRoot
Set-Location $root
function Falhar($msg) { throw "Brunno Car: $msg" }
foreach ($f in @('BrunnoCar-backend.jar','BrunnoCar-auditoria.jar','BrunnoCar-frontend.zip','schema_brunno.sql')) {
  if (!(Test-Path (Join-Path $root $f))) { Falhar "Faltando $f. Extraia o ZIP completo." }
}
if (!(Get-Command java.exe -ErrorAction SilentlyContinue)) { Falhar 'Java 17 nao encontrado no PATH.' }
$py = Get-Command py.exe -ErrorAction SilentlyContinue
if (!$py) { $py = Get-Command python.exe -ErrorAction SilentlyContinue }
if (!$py) { Falhar 'Python nao encontrado no PATH.' }
$mysqlCmd = Get-Command mysql.exe -ErrorAction SilentlyContinue
$mysql = if ($mysqlCmd) { $mysqlCmd.Source } else { $null }
if (!$mysql) {
  foreach ($c in @('C:\xampp\mysql\bin\mysql.exe','C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe','C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe')) {
    if (Test-Path $c) { $mysql = $c; break }
  }
}
if (!$mysql) { Falhar 'Cliente mysql.exe nao encontrado. Confira XAMPP ou instalacao MySQL.' }
New-Item -ItemType Directory -Force -Path @((Join-Path $root 'logs'),(Join-Path $root 'IMG')) | Out-Null
$file = Join-Path $root '.env.demo.local'
if (!(Test-Path $file)) {
  $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
  try { $bytes = New-Object byte[] 32; $rng.GetBytes($bytes); $jwt = [Convert]::ToBase64String($bytes) } finally { $rng.Dispose() }
  $djangoKey = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
  @"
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
IMAGENS_DIRETORIO=IMG
RABBITMQ_ENABLED=true
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=aluno
RABBITMQ_PASSWORD='12345'
RABBITMQ_QUEUE=brunno
RABBITMQ_RECEIVE_QUEUE=brunno
DJANGO_DEBUG=true
DJANGO_ALLOWED_HOSTS=127.0.0.1,localhost
DJANGO_SECRET_KEY='$djangoKey'
API_BASE_URL=http://127.0.0.1:8080
"@ | Set-Content -LiteralPath $file -Encoding UTF8
  Write-Host 'Criado .env.demo.local: MySQL aluno/12345 confirmado; RabbitMQ aluno/12345 provisório.'
}
Get-Content -LiteralPath $file | ForEach-Object {
  $line = $_.Trim()
  if ($line -and !$line.StartsWith('#')) {
    if ($line -notmatch '^([A-Z][A-Z0-9_]*)=(.*)$') { Falhar 'Linha invalida no .env.demo.local' }
    $name = $Matches[1]; $value = $Matches[2].Trim().Trim("'").Trim('"')
    [Environment]::SetEnvironmentVariable($name,$value,'Process')
  }
}
if ($env:DB_NAME -ne 'brunno' -or $env:DJANGO_DEBUG -ne 'true') { Falhar 'Este iniciador e exclusivo de brunno e demo localhost.' }
foreach ($port in @(8000,8080)) {
  if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) { Falhar "Porta $port ocupada. Pare a instancia anterior." }
}
$ini = [IO.Path]::GetTempFileName()
try {
  $mycfg = @"
[client]
host=$env:DB_HOST
port=$env:DB_PORT
user=$env:DB_USER
password=$env:DB_PASSWORD
"@
  [IO.File]::WriteAllText($ini, $mycfg, [Text.Encoding]::ASCII)
  & $mysql "--defaults-extra-file=$ini" '-N' '-B' '-e' 'SELECT 1;' | Out-Null
  if ($LASTEXITCODE -ne 0) { Falhar 'Falha ao conectar ao MySQL como aluno/12345.' }
  $exists = & $mysql "--defaults-extra-file=$ini" '-N' '-B' '-e' "SELECT SCHEMA_NAME FROM INFORMATION_SCHEMA.SCHEMATA WHERE SCHEMA_NAME='brunno';"
  if ($LASTEXITCODE -ne 0) { Falhar 'Erro consultando bancos MySQL.' }
  $doImport = !$exists
  if ($exists) {
    $n = & $mysql "--defaults-extra-file=$ini" '-N' '-B' '-e' "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='brunno' AND TABLE_NAME IN ('usuario','carro','agendamento','log_operacao');"
    if ($LASTEXITCODE -ne 0) { Falhar 'Erro consultando tabelas.' }
    if ($n -eq '0') { $doImport = $true }
    elseif ($n -ne '4') { Falhar "Banco brunno parcialmente configurado ($n/4 tabelas). Nao alterei." }
  }
  if ($doImport) {
    Write-Host 'Importando schema_brunno.sql para criar banco/tabelas...'
    Get-Content -LiteralPath (Join-Path $root 'schema_brunno.sql') -Encoding UTF8 | & $mysql "--defaults-extra-file=$ini"
    if ($LASTEXITCODE -ne 0) { Falhar 'Falha ao criar brunno. Confirme privilégio CREATE para usuario aluno.' }
  }
  $num = & $mysql "--defaults-extra-file=$ini" '-N' '-B' '-e' 'SELECT COUNT(*) FROM brunno.usuario;'
  if ($LASTEXITCODE -ne 0) { Falhar 'Falha ao contar usuarios.' }
  if ($num -eq '0') {
    $email = Read-Host 'Banco vazio. E-mail do primeiro ADMIN (Enter para pular)'
    if ($email) {
      $secret = Read-Host 'Senha do ADMIN, minimo 8 caracteres' -AsSecureString
      $pw = ([System.Net.NetworkCredential]::new('', $secret)).Password
      if ($pw.Length -lt 8) { Falhar 'Senha ADMIN deve ter 8+ caracteres.' }
      $env:ADMIN_BOOTSTRAP_ENABLED='true'
      $env:ADMIN_NOME='Administrador'
      $env:ADMIN_EMAIL=$email
      $env:ADMIN_SENHA=$pw
    }
  }
}
finally { Remove-Item $ini -Force -ErrorAction SilentlyContinue }
$front = Join-Path $root 'frontend'
if (!(Test-Path (Join-Path $front 'manage.py'))) { Expand-Archive (Join-Path $root 'BrunnoCar-frontend.zip') -DestinationPath $front -Force }
$python = Join-Path $front '.venv\Scripts\python.exe'
if (!(Test-Path $python)) {
  if ($py.Name -eq 'py.exe') { & $py.Source -3 -m venv (Join-Path $front '.venv') }
  else { & $py.Source -m venv (Join-Path $front '.venv') }
  if ($LASTEXITCODE -ne 0) { Falhar 'Falha criando venv Python.' }
}
$modulosInstalados = $false
try {
  & $python -c 'import django,requests' 2>$null
  $modulosInstalados = ($LASTEXITCODE -eq 0)
} catch { $modulosInstalados = $false }
if (!$modulosInstalados) {
  Write-Host 'Instalando Django e requests (necessita internet no primeiro uso)...'
  & $python -m pip install -r (Join-Path $front 'requirements.txt')
  if ($LASTEXITCODE -ne 0) { Falhar 'Erro ao instalar Django/requests.' }
}
Push-Location $front
try {
  & $python manage.py migrate --noinput
  if ($LASTEXITCODE -ne 0) { Falhar 'Erro na base de sessoes Django.' }
} finally { Pop-Location }
$rabbit = $false
if ($env:RABBITMQ_ENABLED -eq 'true') {
  $c = Test-NetConnection $env:RABBITMQ_HOST -Port ([int]$env:RABBITMQ_PORT) -WarningAction SilentlyContinue
  $rabbit = [bool]$c.TcpTestSucceeded
}
if (!$rabbit) {
  $env:RABBITMQ_ENABLED = 'false'
  Write-Warning 'RabbitMQ indisponivel; site iniciara sem auditoria. Confira credenciais e porta.'
}
$jarBack = '"' + (Join-Path $root 'BrunnoCar-backend.jar') + '"'
$jarAudit = '"' + (Join-Path $root 'BrunnoCar-auditoria.jar') + '"'
# Forca senha explicitamente vazia no JDBC quando DB_PASSWORD nao tem conteudo.
# Isso evita defaults de builds antigos que tentam conectar com senha.
$backArgs = @('-jar', $jarBack, '--spring.profiles.active=deploy')
$auditArgs = @('-jar', $jarAudit)
if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) {
  $backArgs += '--spring.datasource.password='
  $auditArgs += '--spring.datasource.password='
  Write-Host '[Brunno Car] MySQL configurado com senha vazia para os dois JARs.'
}
$b = Start-Process java.exe -ArgumentList $backArgs -WorkingDirectory $root -RedirectStandardOutput (Join-Path $root 'logs\backend.out.log') -RedirectStandardError (Join-Path $root 'logs\backend.err.log') -PassThru -WindowStyle Hidden
$b.Id | Set-Content (Join-Path $root 'logs\backend.pid')
if ($rabbit) {
  $a = Start-Process java.exe -ArgumentList $auditArgs -WorkingDirectory $root -RedirectStandardOutput (Join-Path $root 'logs\auditoria.out.log') -RedirectStandardError (Join-Path $root 'logs\auditoria.err.log') -PassThru -WindowStyle Hidden
  $a.Id | Set-Content (Join-Path $root 'logs\auditoria.pid')
}
$d = Start-Process $python -ArgumentList @('manage.py','runserver','127.0.0.1:8000','--noreload') -WorkingDirectory $front -RedirectStandardOutput (Join-Path $root 'logs\django.out.log') -RedirectStandardError (Join-Path $root 'logs\django.err.log') -PassThru -WindowStyle Hidden
$d.Id | Set-Content (Join-Path $root 'logs\django.pid')
Write-Host 'Brunno Car iniciada: http://127.0.0.1:8000/'
Write-Host 'Backend: http://127.0.0.1:8080/carro'
Write-Host "Logs: $root\logs"
Write-Host 'Para parar, execute PARAR_DEMO_WINDOWS.bat.'
