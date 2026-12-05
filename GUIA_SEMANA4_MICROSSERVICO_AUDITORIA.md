# Brunno Car — Etapa de auditoria da Semana 4

Este patch **nao altera os testes existentes nem o banco `carros`**. Ele acrescenta um projeto Spring Boot independente, `auditoria-service/`, capaz de gerar seu proprio JAR, consumir a fila `brunno` e gravar na tabela `brunno.log_operacao`. Nao inclui senhas.

## Instalacao no Windows (na pasta TSI4M-LojaCarro)

1. Extraia as pastas e os arquivos do ZIP **na raiz** do projeto existente, sem apagar os arquivos ja existentes.
2. Confirme que esta na branch `TrabalhoFinal`: `git branch --show-current`.
3. Execute `powershell -ExecutionPolicy Bypass -File .\APLICAR_SEPARACAO_LOGS.ps1`. A alteracao no `Receber.java` adiciona apenas uma condicao de inicializacao para o consumidor legado, impedindo que o backend principal consuma a fila. Uma copia de seguranca e criada na pasta temporaria do Windows.
4. Rode `./mvnw.cmd clean test` para conferir que a API e os testes continuam corretos. *O comando utiliza o Maven Wrapper ja incluido no projeto.*
5. Gere o JAR independente: `powershell -ExecutionPolicy Bypass -File .\GERAR_AUDITORIA_JAR.ps1`. O script executa os novos testes e cria `target\deploy-brunno-car\BrunnoCar-auditoria.jar`.
6. Se ainda nao fez isso, gere o JAR principal e o ZIP do Django com `powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1`.

## Execucao com MySQL e RabbitMQ localizados na mesma maquina

- Garanta que o banco **brunno** ja exista com a tabela **log_operacao**. O worker nao cria banco ou tabelas.
- Verifique que o RabbitMQ `localhost:5672` aceite as credenciais entregues pelo professor. A fila `brunno` e duravel.
- Primeiro terminal: `powershell -ExecutionPolicy Bypass -File .\INICIAR_BRUNNOCAR_DEPLOY.ps1`.
- Segundo terminal: `powershell -ExecutionPolicy Bypass -File .\INICIAR_AUDITORIA_SEMANA4.ps1`.
- O backend principal **publica** eventos, mas nao os consome, a menos que seja explicitamente iniciada a antiga classe com a propriedade `app.audit.embedded-consumer.enabled=true`. Nao ative essa propriedade quando o microsservico separado estiver em execucao.
- A variavel `RABBITMQ_RECEIVE_QUEUE` no worker e `RABBITMQ_QUEUE` no backend devem apontar para a mesma fila: `brunno`.
- Os dois processos devem usar os mesmos parametros do banco `brunno`. O frontend Django permanece independente do broker.

## Validacao dos logs

Apos fazer um cadastro ou agendamento, execute no MySQL:

```sql
USE brunno;
SELECT id, entidade, acao, usuario_nome, data_hora, detalhes
FROM log_operacao ORDER BY id DESC LIMIT 20;
```

## Observacoes importantes

- O servico usa confirmacao **manual** no RabbitMQ: so confirma apos executar o INSERT no MySQL; rejeita mensagens invalidas; em erros de persistencia devolve a mensagem a fila. Esta e uma entrega ao menos uma vez: em falhas de comunicacao pode haver duplicatas, e um banco indisponivel pode causar retentativas repetidas. Monitorar e limitar retentativas com DLQ e uma melhoria posterior.
- Se a antiga classe `Receber` for chamada diretamente por testes ou utilitarios, seu codigo foi mantido. O patch so muda o carregamento automatico como componente do Spring.
- Scripts `.ps1` so modificam arquivos quando executados por voce; **extrair este ZIP nao altera automaticamente `Receber.java`**.
- Jamais execute `git add -f deploy/.env.local`; nunca coloque senhas reais no README, repositorio ou pacote final.
- **Nao foi possivel executar o Maven do seu notebook aqui**. Os testes da nova aplicacao estao incluidos, mas precisam ser executados e validados no Windows antes de considerar a separacao concluida.
- Se o professor exigir o microservico de auditoria especificamente em Java, esta proposta atende (Spring Boot sem API HTTP); ele executa como processo independente e gera um JAR proprio.
