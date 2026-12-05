# Brunno Car — Validação, execução e deploy (Semana 4)

Este guia descreve procedimentos de verificação e preparação **sem afirmar que a EC2 já esteja publicada**. Documentação revisada em 04/12/2026.

## 1. Estado verificado

- O backend Spring Boot gera **BrunnoCar-backend.jar**.
- O frontend Django é empacotado como **BrunnoCar-frontend.zip**.
- O projeto independente **auditoria-service/** gera **BrunnoCar-auditoria.jar**.
- O esquema MySQL contém as tabelas **usuario**, **carro**, **agendamento** e **log_operacao**.
- **Validação local registrada em 04/12/2026:** mensagens da fila RabbitMQ **brunno** foram gravadas na tabela **carros.log_operacao** (dois eventos de teste visualizados no phpMyAdmin).
- Os testes Maven foram aprovados no computador de desenvolvimento conforme relato da execução. Esta documentação não representa execução dos testes pela ferramenta de revisão.
- **Deploy EC2 e HTTPS:** ainda pendentes de validação operacional.

## 2. Arquitetura e documentação

- [Arquitetura e fluxo RabbitMQ](ARQUITETURA.md)
- [DER e restrições do banco](DER.md)
- [Endpoints REST](API.md)
- [Guia anterior de preparação da AWS](../GUIA_SEMANA4_DEPLOY.md)

## 3. Build local (Windows, raiz do repositório)

~~~powershell
.\mvnw.cmd clean test
powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
powershell -ExecutionPolicy Bypass -File .\GERAR_AUDITORIA_JAR.ps1
~~~

Artefatos esperados (ignorados pelo Git):

~~~text
target/deploy-brunno-car/
  BrunnoCar-backend.jar
  BrunnoCar-auditoria.jar
  BrunnoCar-frontend.zip
  schema_brunno.sql
~~~

**Atenção ao SQL:** o arquivo gerado **schema_brunno.sql** pode conter CREATE DATABASE, enquanto a instância do professor pode não permitir criar bancos. Para uma instância **brunno já criada**, prefira o esquema versionado **deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql**, após conferir que não existem tabelas de produção a preservar.

## 4. Teste local com MySQL sem senha

O banco local usa **carros** e, no ambiente de desenvolvimento testado, o usuário root possui senha vazia. O arquivo **deploy/.env.example** descreve o servidor do professor (banco **brunno**) e não deve sobrescrever essa configuração do notebook.

Para testar apenas o worker local, com RabbitMQ já ativo:

~~~powershell
$env:DB_HOST = "127.0.0.1"
$env:DB_PORT = "3306"
$env:DB_NAME = "carros"
$env:DB_USER = "root"
$env:DB_PASSWORD = ""
$env:RABBITMQ_HOST = "127.0.0.1"
$env:RABBITMQ_PORT = "5672"
$env:RABBITMQ_USER = "aluno"
$env:RABBITMQ_RECEIVE_QUEUE = "brunno"
$env:RABBITMQ_PASSWORD = Read-Host "Senha do RabbitMQ"

java -jar .\target\deploy-brunno-car\BrunnoCar-auditoria.jar
~~~

Use o **mesmo PowerShell** para variáveis e execução. Não registre senhas em arquivos versionados, histórico compartilhado ou capturas.

Os scripts **INICIAR_AUDITORIA_SEMANA4.ps1**, **INICIAR_BRUNNOCAR_DEPLOY.ps1** e **INICIAR_BRUNNOCAR_DEPLOY.sh** exigem DB_PASSWORD não vazia: são voltados ao arquivo do servidor e **não são adequados ao MySQL root sem senha neste notebook**. Para esse teste local, use os comandos manuais acima. Isso não indica falha de autenticação do RabbitMQ.

Verifique em **phpMyAdmin**:

~~~sql
USE carros;
SELECT id, entidade, acao, usuario_nome, detalhes, data_hora
FROM log_operacao
ORDER BY id DESC
LIMIT 20;
~~~

Confirme a fila no painel RabbitMQ e observe as mensagens do worker, como **[AUDITORIA] Evento gravado**.

## 5. Implantação prevista no servidor do professor

1. Confirmar acesso autorizado à EC2 e se o banco **brunno** já existe. Não executar CREATE/DROP DATABASE na instância compartilhada.
2. Preparar Java 17, Python com Django 5.2, MySQL, RabbitMQ e proxy reverso HTTPS conforme ambiente disponibilizado.
3. Importar o esquema do projeto **somente se as tabelas estiverem ausentes**, com backup prévio.
4. Transferir os **dois JARs** e o **ZIP Django** por canal seguro. Não enviar segredos pelo GitHub.
5. Configurar **deploy/.env.local** fora do repositório, com DB_NAME=brunno, credenciais próprias da EC2, JWT_SECRET_BASE64 e RabbitMQ na fila brunno; aplicar permissão restrita ao arquivo.
6. Iniciar o backend com **--spring.profiles.active=deploy**, mantendo o consumidor embutido desativado. Subir o worker de auditoria como processo independente.
7. Configurar o Django com **API_BASE_URL** apontando ao backend, **DJANGO_DEBUG=false**, chave estável, hosts permitidos e HTTPS; usar Gunicorn atrás de Nginx, não runserver para acesso público.
8. Validar catálogo, login CLIENTE/ADMIN, autorização, imagens, Test Drive, cancelamento e persistência da auditoria. Arquivar evidências de execução e URL final **somente após concluir o deploy**.

## 6. Verificações e demonstração

| Verificação | Evidência sugerida |
| --- | --- |
| Maven backend | Terminal com BUILD SUCCESS e resumo dos testes |
| Maven worker | Resultado do GERAR_AUDITORIA_JAR.ps1 |
| Django | manage.py check e manage.py test catalogo -v 2 |
| RabbitMQ | Fila brunno e estado de consumidores/mensagens |
| Auditoria | Terminal do worker e SELECT de log_operacao |
| Regras | Cliente não acessa painel ADMIN; Test Drive conflitante bloqueado |
| EC2 | URL HTTPS, serviços ativos, banco brunno e logs (somente quando realizados) |

### Limitações e riscos conhecidos

- No worker, falha de gravação causa NACK com retorno à fila. **Pode ocorrer reprocessamento e duplicação de eventos**; ainda não há mecanismo de idempotência nem dead-letter queue.
- O backend principal pode continuar a operação comercial quando falha a publicação de auditoria em alguns fluxos; não afirmar garantia absoluta de auditoria sem teste específico.
- Login Django em produção depende de HTTPS por causa dos cookies Secure.
- Chaves JWT e senhas nunca devem ser publicadas.
- O README/API em Markdown **não substitui Swagger/OpenAPI interativo**, caso seja obrigatório na avaliação.
