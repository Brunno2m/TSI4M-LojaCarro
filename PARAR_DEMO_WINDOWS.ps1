$ErrorActionPreference='Continue'
$root=$PSScriptRoot
foreach ($name in @('django','auditoria','backend')) {
  $file=Join-Path $root "logs\$name.pid"
  if (!(Test-Path $file)) { continue }
  $pidNumber=0
  if (![int]::TryParse((Get-Content $file -Raw).Trim(),[ref]$pidNumber)) { Write-Warning "PID invalido: $file"; continue }
  $process=Get-CimInstance Win32_Process -Filter "ProcessId = $pidNumber" -ErrorAction SilentlyContinue
  $line=[string]$process.CommandLine
  $expected=if($name -eq 'django') {'manage.py'} elseif($name -eq 'backend') {'BrunnoCar-backend.jar'} else {'BrunnoCar-auditoria.jar'}
  if($process -and $line.Contains($expected)) {
    Stop-Process -Id $pidNumber -Force -ErrorAction SilentlyContinue
    Write-Host "Encerrado: $name (PID $pidNumber)"
  } else { Write-Host "PID $pidNumber nao corresponde ao servico $name; nenhum processo estranho foi encerrado." }
  Remove-Item $file -Force -ErrorAction SilentlyContinue
}
