# Testa se portas do MySQL e RabbitMQ estao acessiveis.
# ATENCAO: porta aberta NAO prova senha/usuario nem existencia das tabelas.
$ErrorActionPreference = 'Stop'
Write-Host 'MySQL 127.0.0.1:3306'
Test-NetConnection 127.0.0.1 -Port 3306 | Select-Object ComputerName, RemotePort, TcpTestSucceeded
Write-Host 'RabbitMQ 127.0.0.1:5672'
Test-NetConnection 127.0.0.1 -Port 5672 | Select-Object ComputerName, RemotePort, TcpTestSucceeded
Write-Host 'Para confirmar usuario/senha e dados, inicie o backend e verifique os logs.'
