# Brunno Car | Configuracao MySQL + RabbitMQ (Semana 4)

Este kit serve para **a instancia de laboratorio informada pelo professor**. Os dados de laboratorio estao preenchidos SOMENTE em `deploy/.env.local`, que esta ignorado pelo `.gitignore`. **Nao o envie ao GitHub ou publique em um ZIP compartilhado publicamente.**

## O que esta pronto

- Banco `brunno` em `localhost:3306`, usuario `aluno`, senha informada em sala (preenchida localmente).
- Broker `localhost:5672`, usuario `aluno`, senha de laboratorio, filas de envio e recebimento `brunno`.
- A classe Java `Enviar` usa as variaveis `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, `RABBITMQ_HOST`, `RABBITMQ_QUEUE`; `Receber` usa `RABBITMQ_RECEIVE_QUEUE`. O kit fornece ambas, incluindo o alias `RABBITMQ_USERNAME`.
- O consumidor `Receber` grava os eventos recebidos em `brunno.log_operacao`; mensagens de diagnostico tambem vao para `logs/auditoria.log`.
- Chave JWT independente para o servidor gerada aleatoriamente. Se trocar a chave depois, os tokens anteriores deixam de ser validos.
- `application-dev.properties` preserva por padrao seu banco **local** `carros`, com MySQL `root` (ou `DB_USER`, se definido). Para a aula use exclusivamente o perfil `deploy`.

## Instalacao sem sobrescrever codigo funcional

1. Extraia este ZIP na raiz do projeto `TSI4M-LojaCarro` e mantenha as pastas.
2. Caso ainda nao tenha instalado o **kit corrigido anterior** para a Semana 4, instale-o para obter `PREPARAR_DEPLOY_SEMANA4.ps1`.
3. Execute os testes e gere o JAR (Maven falhara se houver teste quebrado):
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
   ```
4. No servidor da aula, antes de ligar backend, confirme se MySQL e RabbitMQ estao iniciados e se o banco `brunno` existe. O usuario `aluno` pode nao ter permissao para CREATE DATABASE, portanto o professor talvez tenha de criar a base.
5. Caso o banco `brunno` esteja vazio e o usuario possua privilegios para criar tabelas, execute `deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql` nele. **Nao execute o SQL no seu banco local `carros`.**
6. Rode o JAR no **computador que possui os servicos em localhost**, com:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\INICIAR_BRUNNOCAR_DEPLOY.ps1
   ```
   No Linux/EC2, copie o JAR e `deploy/.env.local` por canal seguro, ajuste `chmod 600 deploy/.env.local`, e execute `bash ./INICIAR_BRUNNOCAR_DEPLOY.sh`. Ajuste o caminho do JAR se o copiar para outra pasta.

## Verificar os registros de auditoria

- Em um cliente autenticado, cadastre um Test Drive de um veiculo existente e cancele o agendamento antes da hora marcada.
- Com `RABBITMQ_ENABLED=true` e com broker autenticado, o produtor imprime `[RABBITMQ] Mensagem publicada na fila: brunno` em caso de confirmacao.
- O consumidor imprime `[AUDITORIA] Registro recebido e salvo. ID: ...` quando persiste a mensagem.
- Execute `deploy/VERIFICAR_AUDITORIA.sql` no MySQL. Os eventos tambem aparecem no arquivo `logs/auditoria.log` quando o nivel de log apropriado esta habilitado.
- Se nao aparecer registro, verifique `RABBITMQ_USER`, `RABBITMQ_PASSWORD`, as permissoes para declarar/consumir a fila, e a tabela `brunno.log_operacao`.
- Se `RABBITMQ_QUEUE` e `RABBITMQ_RECEIVE_QUEUE` tiverem o mesmo valor, o proprio backend pode consumir os eventos que publicou. Isso demonstra envio e consumo, **mas nao satisfaz sozinho o requisito de um microsservico de logs separado** do RF07; essa separacao ainda precisa ser implementada/validada.

## Cuidados

- O `localhost` do servidor **nao** e o mesmo `localhost` do seu notebook. Antes do dia do deploy, os servicos locais do professor nao estarao disponiveis no seu Windows.
- Mantenha `.env.local` fora do Git. Antes de commitar, confirme com `git status --short --ignored` ou `git check-ignore -v deploy/.env.local`.
- Nao copie a pasta IMG local com dados reais sem necessidade. As imagens de demonstracao devem ser transferidas de forma controlada.
- `spring.jpa.hibernate.ddl-auto=validate` nao cria tabelas. O SQL deve ser executado **uma vez** no banco certo, evitando sobrescrever um banco existente.
- A configuracao do Django para acesso externo, HTTPS e o service de logs separado continuam passos adicionais antes da entrega final.
