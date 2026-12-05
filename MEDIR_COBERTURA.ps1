# Executar na raiz TSI4M-LojaCarro. Requer Maven Wrapper + JDK 17.
$ErrorActionPreference = 'Stop'
$originalRabbit = [Environment]::GetEnvironmentVariable('RABBITMQ_ENABLED', 'Process')
try {
    # Os testes de unidade usam mocks; nao usam o broker compartilhado do professor.
    $env:RABBITMQ_ENABLED = 'false'
    Write-Host 'Executando testes Java com instrumentacao JaCoCo...' -ForegroundColor Cyan
    & .\mvnw.cmd -B clean org.jacoco:jacoco-maven-plugin:0.8.13:prepare-agent test org.jacoco:jacoco-maven-plugin:0.8.13:report
    if ($LASTEXITCODE -ne 0) { throw "Maven retornou erro $LASTEXITCODE. Corrija antes de avaliar cobertura." }
    $csvFile = Join-Path $PSScriptRoot 'target\site\jacoco\jacoco.csv'
    $htmlFile = Join-Path $PSScriptRoot 'target\site\jacoco\index.html'
    if (-not (Test-Path $csvFile)) { throw 'Relatorio CSV do JaCoCo nao encontrado. Verifique a saida do Maven.' }
    $linhas = Import-Csv $csvFile
    $c = @{LM=0; LC=0; BM=0; BC=0; MM=0; MC=0}
    foreach ($r in $linhas) {
        $c.LM += [int]$r.LINE_MISSED
        $c.LC += [int]$r.LINE_COVERED
        $c.BM += [int]$r.BRANCH_MISSED
        $c.BC += [int]$r.BRANCH_COVERED
        $c.MM += [int]$r.METHOD_MISSED
        $c.MC += [int]$r.METHOD_COVERED
    }
    function Percentual([double]$coberto,[double]$perdido) {
        if (($coberto + $perdido) -eq 0) { return 100.0 }
        return [Math]::Round(100.0 * $coberto / ($coberto+$perdido),2)
    }
    $linhaPct=Percentual $c.LC $c.LM
    $branchPct=Percentual $c.BC $c.BM
    $metodoPct=Percentual $c.MC $c.MM
    Write-Host ''
    Write-Host ('Linhas:         {0:N2}%' -f $linhaPct)
    Write-Host ('Metodos:        {0:N2}%' -f $metodoPct)
    Write-Host ('Ramificacoes:   {0:N2}%' -f $branchPct)
    Write-Host ('Relatorio HTML: {0}' -f $htmlFile)
    if ($linhaPct -gt 85) {
        Write-Host 'META ACIMA DE 85% DE LINHAS: ATINGIDA' -ForegroundColor Green
    } else {
        Write-Host 'META ACIMA DE 85% DE LINHAS: AINDA NAO ATINGIDA' -ForegroundColor Yellow
        Write-Host 'Consulte no relatorio HTML as classes e as linhas ainda nao cobertas.'
    }
} finally {
    if ($null -eq $originalRabbit) {
        [Environment]::SetEnvironmentVariable('RABBITMQ_ENABLED',$null,'Process')
    } else {
        $env:RABBITMQ_ENABLED=$originalRabbit
    }
}
