# Brunno Car — LojaCarro | Trabalho Final

Projeto da disciplina **Desenvolvimento Web na Nuvem**, do Instituto Federal do Rio Grande do Norte (IFRN).

**Repositório:** [Brunno2m/TSI4M-LojaCarro](https://github.com/Brunno2m/TSI4M-LojaCarro/tree/TrabalhoFinal)  
**Branch:** `TrabalhoFinal`  
**Situação:** Semanas **1, 2 e 3** implementadas; **Semana 4** com JARs do backend e auditoria independente gerados, ZIP Django preparado e integração RabbitMQ → MySQL validada localmente. **Deploy AWS pendente.**  
**Identidade visual:** **Brunno Car**, com tema premium em preto, dourado e cinza.  
**Última atualização documental:** 04/12/2026.

**Execução simplificada (extrair e iniciar):** [README rápido e pacote automático](README_EXECUCAO_RAPIDA.md) — gera um ZIP com inicializadores Windows e Linux, banco `brunno`, frontend, backend e auditoria.

**Guia prático para demonstração na máquina do professor:** [README de execução AWS em localhost](README_EXECUCAO_AWS_LOCALHOST.md). Inclui MySQL do professor com usuário `aluno` e senha de laboratório `12345`, criação do banco `brunno`, inicialização dos dois JARs e frontend Django em Linux ou Windows.

## 1. Sobre o projeto

A **Brunno Car** é a identidade visual e comercial do projeto de software **LojaCarro**. A aplicação simula uma concessionária de veículos: visitantes podem consultar o catálogo, ver fotografias, pesquisar carros e consultar detalhes. Clientes podem criar conta, entrar e **agendar Test Drives de 30 minutos**. Administradores gerenciam veículos, clientes e reservas.

O trabalho evolui a partir de uma base Java/Spring Boot existente, utilizando o Django como frontend para as páginas web. O novo visual foi desenvolvido com **preto, dourado e camadas de cinza**, incluindo logotipo próprio. A mudança de marca não altera o nome dos pacotes Java, o banco MySQL `carros` nem o histórico do repositório.

## 2. Como o sistema funciona

```text
Navegador
    |
    v
Django (http://127.0.0.1:8000)
    |  Requisições HTTP/JSON e JWT
    v
Spring Boot (http://localhost:8080)
    |                 |
    v                 v
MySQL (carros)    Pasta IMG/ (fotografias)

Spring Boot publica eventos na fila `brunno` do RabbitMQ. Um **microsserviço independente**, em `auditoria-service/`, consome esses eventos e grava os registros na tabela MySQL `log_operacao`. O consumidor legado do backend está desativado por padrão.
```

O **Django mostra as páginas e recebe os formulários**. O **Spring Boot aplica as regras do sistema, valida o JWT e acessa o MySQL**. Os dados de usuários e veículos não são gravados diretamente pelo Django.

O Django utiliza um pequeno banco SQLite local **somente para sessões de acesso**. Esse arquivo não substitui o MySQL da aplicação.

### Tecnologias

| Parte | Tecnologias |
| --- | --- |
| Backend | Java 17, Spring Boot 3.5.7, Spring Security, JPA/Hibernate |
| Frontend | Python, Django 5.2 LTS, HTML, CSS e JavaScript |
| Banco principal | MySQL (`carros`) |
| Sessões do frontend | SQLite local do Django |
| Segurança | Login por e-mail e senha, BCrypt, JWT (1 hora), perfis ADMIN e CLIENTE |
| Imagens | Arquivos JPG, JPEG, PNG e WebP, armazenados em `IMG/` |
| Mensageria | RabbitMQ com fila `brunno` e confirmação manual após gravação |
| Microsserviço independente | Spring Boot, JDBC e MySQL para auditoria |
| Testes | JUnit 5, Mockito, Spring Boot Test, MockMvc, H2, Django Test Framework, Selenium WebDriver (Chrome), Postman |
| Versionamento e automação | Git, GitHub e GitHub Actions |

## 3. O que já foi feito

### Semana 1 — Backend

- Reorganização das classes Java e retirada dos módulos antigos que não fazem parte do trabalho final.
- Criação do banco `carros` com quatro tabelas: `usuario`, `carro`, `agendamento` e `log_operacao`.
- Cadastro, consulta, edição, venda e desativação lógica de veículos.
- Upload e validação de fotografias. A foto é mantida na edição quando nenhuma imagem nova é enviada.
- Catálogo público com filtros e exibição apenas dos veículos `DISPONIVEL`.
- Cadastro de clientes, autenticação JWT e proteção das rotas por perfil.
- Preparação das classes de envio e recebimento de eventos RabbitMQ.
- Revisão dos testes Java e configuração de execução automática no GitHub Actions.

### Semana 2 — Frontend Django

- Página inicial e catálogo público com fotografias, detalhes e filtros.
- Integração real com a API Spring Boot e o banco MySQL.
- Cadastro público de clientes e tela de login.
- Sessão no Django utilizando o token JWT gerado pelo Spring Boot.
- Painel administrativo com informações do estoque.
- Cadastro e edição de veículos com fotografia, marcação como vendido e desativação lógica.
- Atualização do catálogo após as alterações feitas pelo administrador.
- Listagem de clientes, cadastro administrativo de clientes e opção **Excluir acesso**.
- Bloqueio do painel para usuários com perfil `CLIENTE`.

**Importante:** “Excluir acesso” não apaga o cliente do banco. A ação altera `ativo` para `false` (ou `0` no MySQL), preservando o histórico. O cliente desativado não consegue realizar um novo login. Tokens emitidos antes da desativação ainda podem continuar válidos até expirar; a revogação imediata é uma melhoria futura.


### Semana 3 — Agendamento de Test Drive e identidade Brunno Car

- Criação de agendamentos de **30 minutos**, associados ao cliente autenticado e ao veículo.
- Consulta pública da disponibilidade por veículo, data e horário.
- Validação de datas futuras, dias e horários de funcionamento e disponibilidade do veículo.
- Bloqueio de horários conflitantes; a gravação usa transação e bloqueio pessimista do veículo para proteger reservas concorrentes.
- Consulta de agendamentos do cliente em **Meus Test Drives**.
- Cancelamento de reservas futuras com alteração de status para `CANCELADO` e registro de `cancelado_em`; o histórico permanece no MySQL e o horário é liberado para novas reservas.
- Visão administrativa dos agendamentos com filtros por data e veículo, além das ações autorizadas de iniciar, concluir e cancelar.
- Integração entre as telas Django, a API Spring Boot e o MySQL.
- Renovação visual do frontend: **Brunno Car**, com logotipo, cores preto/dourado/cinza e estilo responsivo.
- Testes específicos da entrega: **12 unitários Java, 9 de integração Spring Boot, 17 Django e 8 Selenium**.
- **Selenium E2E: 8 testes executados, resultado `OK`, duração total de 254,353 segundos** (resultado comunicado após execução no computador de desenvolvimento).

**Validações manuais realizadas:** cadastro e login do cliente, consulta de disponibilidade, criação de agendamento, bloqueio de reserva conflitante (HTTP 409), consulta administrativa, cancelamento, persistência do status no MySQL e liberação posterior do horário (`LIVRE`).
### Semana 4 — Auditoria independente e preparação da implantação

O projeto passou a conter um **microsserviço de auditoria independente** (`auditoria-service/`), que gera o arquivo `BrunnoCar-auditoria.jar`. O backend Spring Boot publica eventos na fila RabbitMQ `brunno`; o microsserviço consome e persiste os eventos no MySQL. O consumidor legado `Receber.java` fica desativado por padrão e só é inicializado se `app.audit.embedded-consumer.enabled=true` for configurada.

**Validação local em 04/12/2026:** mensagens de teste foram consumidas do RabbitMQ e gravadas na tabela `carros.log_operacao`, confirmadas no phpMyAdmin. Os artefatos `BrunnoCar-backend.jar`, `BrunnoCar-auditoria.jar`, `BrunnoCar-frontend.zip` e `schema_brunno.sql` foram gerados no computador do desenvolvedor; arquivos compilados permanecem fora do GitHub. **A EC2 do professor ainda não foi implantada nem validada.**

Na raiz do projeto Windows:

```powershell
powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
powershell -ExecutionPolicy Bypass -File .\GERAR_AUDITORIA_JAR.ps1
```

O script de deploy gera o SQL `schema_brunno.sql` com `CREATE DATABASE`; **se o professor já forneceu o banco `brunno`**, use o arquivo versionado `deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql`, após conferir backup e permissões.

**Ambientes distintos:** no Windows, os testes de auditoria foram feitos no banco `carros`, usuário `root` e **senha vazia**. Os scripts `INICIAR_AUDITORIA_SEMANA4.ps1` e `INICIAR_BRUNNOCAR_DEPLOY.ps1` leem `deploy/.env.local` e **exigem senha de banco preenchida**; portanto, para esse teste específico sem senha, inicie o worker manualmente com as variáveis `DB_NAME=carros`, `DB_USER=root` e `DB_PASSWORD=""` no mesmo PowerShell. Para a AWS, configure o banco `brunno` e as credenciais próprias do servidor, nunca salvas no GitHub.

**Documentação complementar:** [arquitetura e fluxos](docs/ARQUITETURA.md), [DER](docs/DER.md), [API REST](docs/API.md) e [validação/deploy AWS](docs/VALIDACAO_E_DEPLOY.md).

**Limitação conhecida:** a entrega RabbitMQ é *ao menos uma vez*; falhas podem ocasionar duplicatas de auditoria. Não há idempotência nem DLQ implementadas no microsserviço atual.

## 4. Estrutura das pastas

```text
TSI4M-LojaCarro/
├── .github/workflows/              # Automação de testes Java
├── database/                       # Script SQL do banco carros
├── src/
│   ├── main/java/                  # Spring Boot: controllers, services, models, DTOs
│   │   └── .../LojaCarro/
│   │       ├── controllers/AgendamentoController.java
│   │       └── services/AgendamentoService.java
│   ├── main/resources/             # Configurações Java
│   └── test/java/                  # Testes unitários e de integração Java
├── frontend/
│   ├── catalogo/
│   │   ├── templates/catalogo/     # Páginas e formulários HTML
│   │   ├── static/catalogo/        # Estilos premium e logotipo
│   │   ├── api.py                  # Comunicação HTTP com Spring Boot
│   │   ├── agendamentos_api.py     # Chamadas REST para Test Drives
│   │   ├── forms_agendamentos.py   # Validação do formulário
│   │   ├── views_agendamentos.py   # Telas do cliente e do administrador
│   │   └── test_agendamentos.py    # Testes automatizados Django
│   ├── tests_e2e/                   # Testes Selenium (adicionar ao Git)
│   │   └── test_selenium_brunno_car.py
│   ├── config/                     # Configuração Django
│   ├── manage.py
│   ├── requirements.txt
│   └── README.md
├── IMG/                            # Fotos enviadas em desenvolvimento
├── pom.xml
├── mvnw.cmd
└── README.MD                       # Este guia
```

> **Observação:** a suíte Selenium foi executada localmente, mas o arquivo `frontend/tests_e2e/test_selenium_brunno_car.py` ainda não foi encontrado na branch remota no momento desta atualização documental. É necessário versioná-lo para que outras pessoas consigam repetir os testes somente com um clone do repositório.

## 5. Como executar no Windows (IntelliJ + PowerShell)

Para trabalhar com o projeto, vamos usar **dois servidores ao mesmo tempo**: Java na porta `8080` e Django na porta `8000`.

### Passo 1 — O que precisa estar instalado

- Java JDK 17;
- MySQL e MySQL Workbench;
- Python 3.14 (ou outra versão compatível com o Django indicado em `requirements.txt`);
- IntelliJ IDEA ou outro editor;
- Git.

O projeto já possui o Maven Wrapper. Não é necessário instalar Maven separadamente.

### Passo 2 — Preparar o MySQL

Abra o MySQL Workbench e confira se o banco `carros` existe. Em uma **instalação nova**, execute o arquivo:

`database/schema_carros_trabalho_final.sql`

**Atenção:** se você já criou as tabelas e cadastrou veículos ou clientes, **não apague nem recrie o banco**. Basta mantê-lo iniciado.

Para conferir os veículos:

```sql
USE carros;
SELECT id, marca, modelo, preco, situacao FROM carro ORDER BY id;
```

### Passo 3 — Configurar o Spring Boot

No IntelliJ, abra **Run → Edit Configurations → Environment variables** e confira:

| Variável | Para que serve |
| --- | --- |
| `SERVER` | Perfil de execução; para desenvolvimento, `dev` |
| `DB_PASSWORD` | Senha da conexão MySQL local |
| `JWT_SECRET_BASE64` | Chave JWT em Base64 (mínimo de 32 bytes quando decodificada) |
| `ADMIN_BOOTSTRAP_ENABLED` | `false` quando o administrador já existe |
| `RABBITMQ_ENABLED` | `false` para rodar sem broker; `true` para usar RabbitMQ |
| `RABBITMQ_HOST` | Endereço do servidor RabbitMQ, quando utilizado |
| `RABBITMQ_USER` | Usuário fornecido para o RabbitMQ |
| `RABBITMQ_PASSWORD` | Senha fornecida para o RabbitMQ |
| `RABBITMQ_QUEUE` | Fila de envio, conforme configuração da disciplina |
| `RABBITMQ_RECEIVE_QUEUE` | Fila de recebimento, conforme configuração da disciplina |

**Não coloque senhas reais, tokens ou chaves no README ou no GitHub.** Preserve a mesma chave JWT entre reinicializações quando necessário. Se o administrador já foi cadastrado, não é preciso cadastrá-lo outra vez.

O RabbitMQ não é necessário para consultar o catálogo ou usar o painel local. Para testes sem broker, utilize `RABBITMQ_ENABLED=false`. O projeto usa a porta AMQP `5672` na implementação atual.

### Passo 4 — Iniciar o backend

Pelo IntelliJ, execute a classe principal `LojaCarroApplication` com as variáveis configuradas. Como alternativa, no terminal com as mesmas variáveis definidas:

```powershell
.\mvnw.cmd spring-boot:run
```

Confirme que a API responde em:

- [http://localhost:8080/carro](http://localhost:8080/carro) — lista pública em JSON;
- `http://localhost:8080/carro/1/foto` — fotografia do veículo de ID 1, se ele existir e estiver disponível.

Se a API não iniciar, confira primeiro o MySQL, a variável `DB_PASSWORD` e a chave `JWT_SECRET_BASE64`.

### Passo 5 — Preparar o frontend Django

Abra **outro terminal PowerShell**, a partir da raiz do repositório:

```powershell
cd frontend
```

Se ainda não existir a pasta `.venv`, crie o ambiente virtual:

```powershell
py -3.14 -m venv .venv
```

Instale as dependências:

```powershell
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
```

Na primeira execução do Django, crie as tabelas **de sessão** locais:

```powershell
.\.venv\Scripts\python.exe manage.py migrate
```

Essa migration é do SQLite do Django. **Ela não altera as tabelas `usuario`, `carro`, `agendamento` ou `log_operacao` do MySQL.** Nas próximas execuções, normalmente não é necessário repetir esse passo.

Confira a configuração e inicie o frontend:

```powershell
.\.venv\Scripts\python.exe manage.py check
.\.venv\Scripts\python.exe manage.py runserver
```

Agora acesse [http://127.0.0.1:8000/](http://127.0.0.1:8000/).

> **Dica:** deixe o Spring Boot rodando na porta `8080` e o Django na `8000`. O Django busca os carros pela API `http://localhost:8080`. Se a API estiver desligada, o catálogo não conseguirá carregar os dados.

### Passo 6 — Entrar no sistema

- **Visitante:** pode abrir o catálogo sem login.
- **Cliente:** usa a página `/cadastro/` para criar conta e `/entrar/` para fazer login.
- **Administrador:** entra em `/entrar/` com o **mesmo e-mail e senha já usados no Postman**. Não existe uma senha separada para o Django.

Endereços úteis:

| Página | URL local |
| --- | --- |
| Início | `http://127.0.0.1:8000/` |
| Catálogo | `http://127.0.0.1:8000/veiculos/` |
| Login | `http://127.0.0.1:8000/entrar/` |
| Cadastro público | `http://127.0.0.1:8000/cadastro/` |
| Painel do administrador | `http://127.0.0.1:8000/painel/` |
| Clientes cadastrados | `http://127.0.0.1:8000/painel/clientes/` |
| Novo cliente (admin) | `http://127.0.0.1:8000/painel/clientes/novo/` |
| Novo veículo (admin) | `http://127.0.0.1:8000/painel/veiculos/novo/` |
| Agendar Test Drive | `http://127.0.0.1:8000/veiculos/{id}/agendar/` |
| Meus Test Drives | `http://127.0.0.1:8000/meus-agendamentos/` |
| Gestão de Test Drives | `http://127.0.0.1:8000/painel/agendamentos/` |

O administrador pode gerenciar os carros e os clientes. Um cliente comum não pode entrar no painel.

**Sobre o login:** o JWT do backend dura uma hora. Ao expirar, entre novamente. Não precisa criar outra conta. Em desenvolvimento, reiniciar o Django pode invalidar sessões caso não esteja definida uma `DJANGO_SECRET_KEY` estável.

## 6. Principais endpoints do Spring Boot

| Método | Endpoint | Quem pode usar |
| --- | --- | --- |
| GET | `/carro` | Público |
| GET | `/carro/{id}` e `/carro/{id}/foto` | Público (somente disponível) |
| POST | `/auth/cadastro` | Público (cria CLIENTE) |
| POST | `/auth/login` | Público |
| GET | `/auth/clientes` | ADMIN |
| POST | `/auth/clientes` | ADMIN (cria CLIENTE) |
| DELETE | `/auth/clientes/{id}` | ADMIN (desativa CLIENTE) |
| GET | `/carro/admin` | ADMIN |
| POST | `/carro` ou `/carro/salvar` | ADMIN (dados + fotografia) |
| PUT | `/carro/{id}` | ADMIN (atualiza veículo) |
| PATCH | `/carro/{id}/vender` | ADMIN |
| DELETE | `/carro/{id}` | ADMIN (desativação lógica) |
| GET | `/carro/logs` | ADMIN |
| GET | `/api/agendamentos/disponibilidade?carroId={id}&inicio={dataHora}` | Público |
| POST | `/api/agendamentos` | CLIENTE |
| GET | `/api/agendamentos/meus` | CLIENTE |
| GET | `/api/agendamentos/{id}` | Cliente proprietário ou ADMIN |
| PATCH | `/api/agendamentos/{id}/cancelar` | Cliente proprietário ou ADMIN |
| GET | `/api/agendamentos/admin` | ADMIN |
| PATCH | `/api/agendamentos/{id}/iniciar` | ADMIN |
| PATCH | `/api/agendamentos/{id}/concluir` | ADMIN |

O cadastro e a edição de carros enviam duas partes `multipart/form-data`: `dados`, com JSON e tipo `application/json`, e `foto`, com a imagem (obrigatória no cadastro e opcional na edição).

## 7. Testes realizados e como repetir

A validação da Semana 3 usa quatro níveis complementares, além dos testes manuais no Postman e no navegador.

### 7.1. Resumo dos testes específicos da Semana 3

| Tipo de teste | Ferramentas | Arquivo principal | Casos implementados | Situação |
| --- | --- | --- | ---: | --- |
| Unitários Java | JUnit 5, Mockito | `AgendamentoServiceTest.java` | 12 | Implementados; execução abrangida pela suíte Maven |
| Integração Java | Spring Boot Test, MockMvc, H2 | `AgendamentoIntegracaoTest.java` | 9 | Implementados; execução abrangida pela suíte Maven |
| Frontend Django | Django TestCase e mocks da API | `test_agendamentos.py` | 17 | Implementados; execução via Django |
| Interface real / E2E | Selenium WebDriver, Chrome, Python `unittest` | `tests_e2e/test_selenium_brunno_car.py` | 8 | **8/8 aprovados — `OK`** |
| **Total específico** | | | **46** | Consulte o resultado individual de cada ferramenta |

> Os 46 são o total dos **casos identificados nesses quatro arquivos da Semana 3**, não o total de testes de todo o repositório. Não foi apresentado aqui um log novo e completo do Maven e do Django para atribuir status final a todas as demais suítes.

### 7.2. Testes unitários — JUnit e Mockito

Arquivo: `src/test/java/br/org/edu/ifrn/LojaCarro/services/AgendamentoServiceTest.java`.

Cobrem criação de reservas de 30 minutos, auditoria, conflitos de horário, clientes inativos, veículos vendidos, datas passadas, horário de funcionamento, disponibilidade, cancelamento, autorização e filtros administrativos.

Na **raiz do projeto**, execute:

```powershell
.\mvnw.cmd clean test
```

O comando também executa os demais testes Java do projeto. Em uma execução anterior da Semana 3, a suíte Java apresentou **50 testes sem falhas**, resultado que deve ser novamente conferido quando o código for alterado.

### 7.3. Testes de integração — Spring Boot, MockMvc e H2

Arquivo: `src/test/java/br/org/edu/ifrn/LojaCarro/controllers/AgendamentoIntegracaoTest.java`.

Incluem login JWT, rotas protegidas, persistência no H2, conflitos HTTP 409, cancelamento e reutilização do horário, isolamento de reservas entre clientes e operações exclusivas do administrador.

O mesmo comando Maven executa esses testes:

```powershell
.\mvnw.cmd clean test
```

O H2 é usado no ambiente de testes automatizados; em uso normal, os dados são persistidos no MySQL `carros`.

### 7.4. Testes do frontend — Django

Arquivo: `frontend/catalogo/test_agendamentos.py`.

Os testes abrangem autorização das páginas, autenticação de sessão, formulário de Test Drive, apresentação de horários livres ou ocupados, criação, cancelamento, proteção CSRF e gestão administrativa.

No terminal da pasta `frontend`:

```powershell
.\.venv\Scripts\python.exe manage.py check
.\.venv\Scripts\python.exe manage.py test catalogo -v 2
```

O Django TestCase usa mocks para a comunicação com a API em cenários específicos. O Selenium, descrito abaixo, complementa os testes verificando a integração real pelo navegador.

### 7.5. Testes Selenium — navegação de ponta a ponta (E2E)

Arquivo: `frontend/tests_e2e/test_selenium_brunno_car.py` (suíte local a ser adicionada ao repositório).

A suíte contém oito cenários: identidade visual e navegação inicial, catálogo, acesso à área restrita, login de cliente, agendamento/cancelamento/liberação de horário, bloqueio de acesso administrativo ao cliente, painel de reservas e conflito entre clientes.

**Resultado obtido no ambiente de desenvolvimento:**

```text
Ran 8 tests in 254.353s

OK
```

Isso significa **oito executados, oito aprovados, nenhuma falha e nenhum teste ignorado**, conforme resultado informado ao final da execução.

**Pré-requisitos:** Chrome, Selenium instalado no ambiente virtual Python, Spring Boot ativo na porta `8080` e Django ativo na porta `8000`. Usar contas e veículos próprios para testes, pois cenários E2E criam e cancelam reservas no MySQL.

Para instalar o Selenium, caso necessário:

```powershell
cd frontend
.\.venv\Scripts\python.exe -m pip install selenium
```

Abra três terminais: um com o Spring Boot, outro com o servidor Django e um terceiro para o Selenium.

**Terminal Django (`frontend`):**

```powershell
.\.venv\Scripts\python.exe manage.py runserver 127.0.0.1:8000
```

**Terminal Selenium (`frontend`):**

```powershell
$env:E2E_CARRO_ID = "6"  # Substituir pelo ID de um veículo disponível para testes
$env:E2E_CLIENT_EMAIL = "cliente-teste@exemplo.com"
$env:E2E_CLIENT_PASSWORD = Read-Host "Senha do cliente de teste"
$env:E2E_ADMIN_EMAIL = "admin-teste@exemplo.com"
$env:E2E_ADMIN_PASSWORD = Read-Host "Senha do administrador de teste"
$env:E2E_CLIENTE2_EMAIL = "outro-cliente@exemplo.com"
$env:E2E_CLIENTE2_PASSWORD = Read-Host "Senha do segundo cliente de teste"

.\.venv\Scripts\python.exe -m unittest discover -s tests_e2e -p "test_*.py" -v
```

Utilize os e-mails das contas **efetivamente cadastradas** no ambiente de teste. As variáveis acima são apenas exemplos; senhas e tokens não devem ser versionados.

Para executar mais devagar, acompanhando o navegador (modo demonstração):

```powershell
$env:E2E_DEMO = "1"
$env:E2E_HEADLESS = "0"
$env:E2E_STEP_DELAY = "3"
$env:E2E_FINAL_DELAY = "10"
$env:E2E_SCREENSHOT_ALL = "1"

.\.venv\Scripts\python.exe -m unittest discover -s tests_e2e -p "test_*.py" -v
```

A suíte pode salvar capturas em `frontend/evidencias_selenium/`, conforme a configuração da versão instalada. A existência de capturas deve ser verificada antes de anexá-las à entrega. Não publique imagens com dados pessoais ou credenciais.

### 7.6. Testes manuais — Postman, Django e MySQL

Foram verificados: criação de agendamentos, retorno HTTP `409 Conflict` para horário ocupado, status `CANCELADO`, preenchimento de `cancelado_em`, liberação do horário (`LIVRE`), listagem no painel e fluxo de cancelamento do cliente.

Exemplo de verificação no MySQL:

```sql
USE carros;
SELECT id, usuario_id, carro_id, inicio, fim, status, cancelado_em
FROM agendamento
ORDER BY id DESC;
```

Esses testes manuais complementam a automação ao verificar a aplicação usando MySQL real.

### 7.7. Integração contínua

O workflow `.github/workflows/maven.yml` executa a suíte Java na branch `TrabalhoFinal`. A execução do Django e do Selenium no GitHub Actions ainda não foi configurada para esta documentação.

Para uma apresentação acadêmica, recomenda-se arquivar capturas do Maven, Django, Selenium (`Ran 8 tests ... OK`) e telas do Test Drive, identificando data, cenário, expectativa e resultado.

## 8. Pendências e melhorias futuras

As funcionalidades centrais da Semana 3 — agendamento, consulta de disponibilidade, cancelamento, gestão administrativa e integração com o Django — **já foram implementadas e verificadas nos fluxos relatados**.

Itens para evoluções posteriores:

- Versionar a suíte Selenium local em `frontend/tests_e2e/` e, se desejado, arquivar evidências de execução no repositório sem dados sensíveis.
- Ampliar o GitHub Actions para executar também os testes Django e, em ambiente apropriado, os testes Selenium.
- Adicionar um teste automatizado específico com **requisições realmente simultâneas**, complementando os cenários de conflito sequencial.
- Revalidar na EC2 a auditoria de operações reais da aplicação; a gravação de mensagens de teste já foi validada localmente.
- Revisar configurações de produção, segredos, HTTPS, armazenamento de fotografias e implantação em nuvem.

Essas melhorias não substituem os testes e fluxos já entregues na Semana 3.

## 9. Observações importantes

Este é um projeto acadêmico em evolução: as funcionalidades da Semana 3 estão implementadas; o empacotamento e a auditoria independente da Semana 4 foram validados localmente, mas o deploy AWS continua pendente. O ambiente descrito neste README é o **ambiente local de testes**, não uma configuração pronta para produção.

Antes de publicar a aplicação em um servidor, será necessário configurar HTTPS, `DJANGO_SECRET_KEY` estável, `DJANGO_DEBUG=false`, hosts permitidos, armazenamento de imagens, proteção de sessões e credenciais externas seguras. A aplicação Java também precisa passar por uma revisão do perfil `prod` e das configurações legadas do RabbitMQ.

---

**Repositório:** [Brunno2m/TSI4M-LojaCarro](https://github.com/Brunno2m/TSI4M-LojaCarro/tree/TrabalhoFinal)  
**Disciplina:** Desenvolvimento Web na Nuvem — IFRN.
