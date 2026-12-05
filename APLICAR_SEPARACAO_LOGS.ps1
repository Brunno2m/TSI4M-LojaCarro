# Mudanca minima: o backend continua PUBLICANDO, mas nao consome mensagens
# automaticamente. O microservico independente gerencia o consumo.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$caminho = Join-Path $raiz 'src/main/java/br/org/edu/ifrn/LojaCarro/mensageria/Receber.java'
if (!(Test-Path -LiteralPath $caminho)) { throw "Classe Receber.java nao encontrada na raiz do projeto." }
$texto = [System.IO.File]::ReadAllText($caminho)
$importacao = 'import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;'
$anotacao = '@ConditionalOnProperty(name = "app.audit.embedded-consumer.enabled", havingValue = "true")'
if (!$texto.Contains($anotacao)) {
    $ancora = 'import org.springframework.stereotype.Component;'
    if (!$texto.Contains($ancora)) { throw "Arquivo diferente do esperado. Nenhum arquivo foi modificado." }
    $texto = $texto.Replace($ancora, "$importacao`n$ancora")
    $padrao = '(?m)^(@Component)(\r?\n)(public class Receber\b)'
    $substituto = '$1$2' + $anotacao + '$2$3'
    $novo = [regex]::Replace($texto, $padrao, $substituto)
    if ($novo -eq $texto) { throw "Nao foi possivel localizar anotacao @Component no Receber. Nenhuma alteracao salva." }
    $copia = Join-Path ([System.IO.Path]::GetTempPath()) ('Receber-antes-da-separacao-' + [guid]::NewGuid().ToString('N') + '.java')
    [System.IO.File]::Copy($caminho, $copia)
    [System.IO.File]::WriteAllText($caminho, $novo, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Receber.java atualizado. Backup em $copia" -ForegroundColor Green
} else {
    Write-Host 'Receber.java ja esta preparado para execucao separada.' -ForegroundColor Green
}
Write-Host 'O backend nao inicia mais o consumidor, salvo se app.audit.embedded-consumer.enabled=true.'
Write-Host 'A classe Enviar.java nao foi modificada.'
