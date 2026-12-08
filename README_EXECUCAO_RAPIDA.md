# Brunno Car — Execução rápida na VM AWS do professor

Este é o modo **extrair e executar** para demonstração **apenas em localhost**, sem publicação na internet.

## O que precisa estar pronto na máquina virtual

- Java 17 (ou compatível), Python 3 com suporte a ambiente virtual e cliente MySQL.
- Servidor MySQL **já ligado** e acessível em `127.0.0.1:3306`.
- Conta do MySQL fornecida pelo professor: **usuário aluno, senha 12345**.
- RabbitMQ em `127.0.0.1:5672` para a auditoria (pode estar desligado se for demonstrar primeiro só o site).
- O usuário `aluno` precisa poder **criar o banco brunno** caso ainda não exista; se não tiver permissão, peça ao professor que crie o banco ou autorize a importação.
- Internet na VM poderá ser necessária **somente na primeira execução**, para instalar pacotes Python.

## Preparar o pacote no seu notebook Windows (uma vez)

Depois de gerar os artefatos com `PREPARAR_DEPLOY_SEMANA4.ps1` e `GERAR_AUDITORIA_JAR.ps1`, execute na raiz do repositório:

~~~powershell
git pull --ff-only origin TrabalhoFinal
powershell -ExecutionPolicy Bypass -File .\MONTAR_PACOTE_DEMO_AWS.ps1
~~~

O arquivo criado será **BrunnoCar_EXECUTAR_AWS.zip**, contendo backend JAR, auditoria JAR, frontend ZIP, schema_brunno.sql e iniciadores Windows/Linux. Envie esse único ZIP à VM do professor.

## Configuracao automatica dos JARs (sem digitar variaveis)

A partir da atualizacao de 08/12/2026, os arquivos da branch `TrabalhoFinal` oferecem configuracoes **padrao apenas para a demonstracao em localhost**:

- Perfil Spring Boot `deploy`: MySQL `127.0.0.1:3306`, banco `brunno`, usuario de laboratorio `aluno` e senha de laboratorio informada no enunciado/README, fila RabbitMQ `brunno`.
- Microsservico de auditoria: os mesmos valores MySQL e RabbitMQ podem ser substituidos por variaveis locais caso as credenciais do broker da VM sejam diferentes.
- Chave JWT: quando ausente, o backend gera uma chave aleatoria **temporaria** somente em `deploy`; o iniciador Windows gera e preserva uma chave no arquivo privado `.env.demo.local`, evitando perda dos tokens entre reinicios.
- Django: por padrao usa a API em `http://127.0.0.1:8080` e pode criar chave de sessao efemera para demo; o iniciador gera chave local estavel.

**Nao copie os valores padrao da demo para producao nem exponha as portas MySQL e RabbitMQ na internet.** A senha do RabbitMQ do professor ainda precisa de confirmacao.

Na pasta extraida do ZIP Windows, use um dos atalhos:

| Arquivo | Efeito |
| --- | --- |
| `INICIAR_DEMO_WINDOWS.bat` | Prepara a base (se autorizado), Django, backend e auditoria; recomendado para demonstracao completa |
| `INICIAR_BACKEND_AWS.bat` | Executa **apenas** o backend, com configuracao da demo carregada automaticamente |
| `INICIAR_AUDITORIA_AWS.bat` | Executa **apenas** o microsservico de logs, com configuracao da demo carregada automaticamente |

Os dois atalhos isolados mostram os logs em primeiro plano e param com **Ctrl+C**. Os tres usam `.env.demo.local` se ele existir, ou criam o arquivo localmente (sem versiona-lo) se estiver ausente. Ao contrario do iniciador completo, os atalhos isolados **nao criam o banco nem instalam dependencias**, portanto prepare o esquema `brunno` primeiro. Nao execute o backend isolado ao mesmo tempo que o iniciador completo, pois ambos usam a porta 8080.

Para reconstruir um pacote que contenha os **JARs novos** (as alteracoes de codigo Java **nao aparecem nos JARs antigos**), no notebook com o repositorio execute:

~~~powershell
git pull --ff-only origin TrabalhoFinal
powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
powershell -ExecutionPolicy Bypass -File .\GERAR_AUDITORIA_JAR.ps1
powershell -ExecutionPolicy Bypass -File .\MONTAR_PACOTE_DEMO_AWS.ps1
~~~

O resultado e `BrunnoCar_EXECUTAR_AWS.zip`. Leve a **versao regenerada** para a VM.

## Na VM — só extrair e iniciar

### Windows

1. Extraia **BrunnoCar_EXECUTAR_AWS.zip** para uma pasta.
2. Dê duplo clique em **INICIAR_DEMO_WINDOWS.bat**.
3. Na primeira execução, se o banco não tiver usuários, informe o e-mail e a senha do administrador (mínimo 8 caracteres), ou pressione Enter para pular.
4. Abra **http://127.0.0.1:8000/** no navegador **da própria VM**.

Para desligar, dê duplo clique em **PARAR_DEMO_WINDOWS.bat**.

### Ubuntu/Linux

1. Extraia o ZIP em uma pasta (ex.: `~/BrunnoCar`).
2. Abra um terminal nessa pasta e execute:

~~~bash
bash INICIAR_DEMO_LINUX.sh
~~~

3. Informe o e-mail e senha inicial do ADMIN se solicitado.
4. Abra **http://127.0.0.1:8000/** no navegador **da própria VM**.

Para desligar:

~~~bash
bash PARAR_DEMO_LINUX.sh
~~~

## O que o iniciador faz automaticamente

1. Verifica se Java, Python, cliente MySQL e arquivos necessários estão disponíveis.
2. Cria na pasta extraída o arquivo `.env.demo.local` com MySQL **aluno/12345**, banco **brunno** e chaves JWT/Django geradas no local.
3. Testa a conexão MySQL e **cria o banco brunno e suas quatro tabelas somente se estiverem ausentes**. Se a estrutura estiver parcialmente criada, para e pede revisão; não apaga dados.
4. Extrai o ZIP do frontend, cria o ambiente virtual Python (se necessário), instala dependências Django e migra apenas a tabela de sessões SQLite.
5. Inicia o backend Java em **127.0.0.1:8080**, o worker de auditoria (se a porta RabbitMQ responder) e o frontend Django em **127.0.0.1:8000**.
6. Registra arquivos de log na pasta **logs/** e PIDs para encerrar apenas os processos da demonstração.

**Importante sobre o RabbitMQ:** o iniciador usa, inicialmente, `RABBITMQ_USER=aluno` e `RABBITMQ_PASSWORD=12345` **como hipótese baseada nos testes locais**. Essa conta **não foi confirmada para a VM AWS**. Se for diferente, abra o arquivo privado `.env.demo.local`, corrija apenas as duas variáveis e reinicie o iniciador. Se não houver RabbitMQ ativo, o site poderá iniciar com auditoria desativada; isso **não valida** o requisito de mensageria.

## Endereços

| Serviço | Endereço |
| --- | --- |
| Aplicação Django | http://127.0.0.1:8000/ |
| API Spring Boot | http://127.0.0.1:8080/carro |
| MySQL | 127.0.0.1:3306, banco brunno |
| RabbitMQ | 127.0.0.1:5672, fila brunno |

## Se algum serviço falhar

Consulte **logs/backend.log**, **logs/auditoria-worker.log** e **logs/django.log** no Linux; no Windows os arquivos de log possuem extensões `.out.log` e `.err.log`.

Se ocorrer erro de criação do banco, normalmente a conta aluno não possui privilégio CREATE DATABASE e o professor deverá autorizar essa operação.

**Limitação:** este script foi preparado para simplificar a demonstração, mas a execução completa ainda deve ser testada na VM real. A automação não instala o MySQL/RabbitMQ e não representa configuração de produção; usa Django DEBUG=true e o servidor de desenvolvimento apenas em loopback. Não abra essas portas na internet.
