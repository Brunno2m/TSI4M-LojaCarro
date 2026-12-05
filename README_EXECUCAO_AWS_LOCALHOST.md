# Brunno Car — README de execução na máquina AWS do professor (localhost)

**Projeto:** Trabalho Final — Desenvolvimento Web na Nuvem (IFRN)  
**Branch:** `TrabalhoFinal` | **Atualizado:** 04/12/2026  
**Finalidade:** executar **backend Spring Boot**, **microsserviço de auditoria** e **frontend Django** na **mesma máquina virtual**, acessando `http://127.0.0.1:8000` pelo navegador dessa máquina.

> Este procedimento é para **demonstração local na VM**. Não é um tutorial de publicação aberta na internet. Mantenha as portas internas privadas. Se for necessário acesso externo real, será preciso configurar proxy reverso e HTTPS.

> **Observação sobre GitHub público:** a senha `12345` foi fornecida para o ambiente acadêmico. Qualquer pessoa com acesso ao repositório público poderá lê-la. Mantenha o MySQL acessível apenas no ambiente autorizado; peça ao professor para trocar essa credencial após a atividade, se aplicável.

## 0. Identificar o pacote e o sistema operacional

O pacote de entrega preparado no notebook deve conter:

~~~text
BrunnoCar_Entrega_AWS/
├── BrunnoCar-backend.jar
├── BrunnoCar-auditoria.jar
├── BrunnoCar-frontend.zip
├── schema_brunno.sql
└── .env.example                   (opcional; pode faltar no ZIP)
~~~

Copie **este README** junto dos arquivos. Caso tenha extraído o **repositório completo** em vez do pacote, os JARs ficam em `target/deploy-brunno-car/`; os demais comandos deste documento assumem que você colocou os três executáveis e o SQL em uma **mesma pasta**.

**Verificações essenciais:**

| Requisito | Linux (Ubuntu) | Windows / PowerShell |
| --- | --- | --- |
| Java 17 ou compatível | `java -version` | `java -version` |
| Python | `python3 --version` | `py --version` ou `python --version` |
| MySQL ativo | `mysql --version` e teste de login | phpMyAdmin ou `mysql.exe` |
| RabbitMQ ativo | `rabbitmq-diagnostics -q ping` (se disponível) | painel do RabbitMQ / Docker |
| Arquivos | `ls -lh` | `Get-ChildItem` |

**Não instale, reinicie ou reconfigure MySQL/RabbitMQ compartilhados sem autorização do professor.** O nome da base `brunno` é diferente do banco `carros` usado no notebook.

---

# PARTE A — Linux / Ubuntu (preferencial na EC2 Linux)

## 1. Extrair os arquivos

Após receber `BrunnoCar_Entrega_AWS.zip` na VM:

~~~bash
mkdir -p ~/BrunnoCar
unzip ~/BrunnoCar_Entrega_AWS.zip -d ~/BrunnoCar
cd ~/BrunnoCar
ls -lh
~~~

Você deve encontrar os dois JARs, o ZIP do Django e `schema_brunno.sql`. Se não houver o arquivo `.env.example`, isso **não impede** a execução; criaremos `.env.local` manualmente.

## 2. Verificar MySQL antes de criar qualquer banco

**Credenciais MySQL informadas pelo professor para este laboratório:** usuário `aluno`, senha `12345`. Esta senha é compartilhada para a atividade; não deve ser reutilizada em outros ambientes. A credencial do RabbitMQ da VM deve ser confirmada separadamente.

~~~bash
mysql -h 127.0.0.1 -P 3306 -u aluno -p -e "SELECT CURRENT_USER(); SHOW DATABASES LIKE 'brunno';"
~~~

Quando aparecer `Enter password:`, digite **`12345`** para a conta MySQL `aluno`. A senha não fica visível na tela. Não use automaticamente essa senha para o RabbitMQ sem conferir com o professor.

- **Se `brunno` não existir:** confirme com o professor que a conta `aluno` possui privilégio `CREATE DATABASE` e execute a importação abaixo. Se não tiver permissão, solicite que o professor crie o banco `brunno` ou conceda as permissões necessárias; depois importe as tabelas conforme a orientação dele.
- **Se `brunno` já existir:** verifique as tabelas; não sobrescreva dados existentes.
- **Se aparecer `Access denied`:** confirme usuário/senha/permissões com o professor; não tente mudar a senha do MySQL compartilhado.
- **Se `mysql: command not found`:** o cliente MySQL pode não estar instalado ou acessível. Verifique um cliente disponibilizado ou solicite permissão para instalar somente o cliente.

### Criar o banco e as tabelas (somente quando autorizado e necessário)

O arquivo `schema_brunno.sql` gerado pelo projeto contém `CREATE DATABASE IF NOT EXISTS brunno` e `USE brunno`.

~~~bash
mysql -h 127.0.0.1 -P 3306 -u aluno -p < schema_brunno.sql
~~~

Depois, valide:

~~~bash
mysql -h 127.0.0.1 -P 3306 -u aluno -p -D brunno -e "SHOW TABLES;"
~~~

**Resultado esperado:** `usuario`, `carro`, `agendamento`, `log_operacao`. Se a conta não tiver privilégio `CREATE`, peça autorização/permissão ao professor.

**Atenção:** o perfil `deploy` do Spring Boot utiliza `spring.jpa.hibernate.ddl-auto=validate`, que **verifica** tabelas; ele não cria o banco automaticamente.

## 3. Criar as variáveis de ambiente locais

Na pasta `~/BrunnoCar`:

~~~bash
umask 077
nano .env.local
~~~

Cole este modelo e preencha os valores privados **somente na VM**:

~~~dotenv
# Execução local da VM
SERVER=deploy
BACKEND_BIND_HOST=127.0.0.1
SERVER_PORT=8080

# Banco principal — credencial informada pelo professor
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=brunno
DB_USER=aluno
DB_PASSWORD='12345'

# Segurança JWT
JWT_SECRET_BASE64='CHAVE_BASE64_GERADA'
ADMIN_BOOTSTRAP_ENABLED=false
IMAGENS_DIRETORIO=IMG

# RabbitMQ: credenciais PRÓPRIAS do broker (não presumir que a senha seja igual à do MySQL)
RABBITMQ_ENABLED=true
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=USUARIO_RABBITMQ
RABBITMQ_PASSWORD='SENHA_RABBITMQ'
RABBITMQ_QUEUE=brunno
RABBITMQ_RECEIVE_QUEUE=brunno

# Django: SOMENTE demonstração em localhost, nunca na internet pública
DJANGO_DEBUG=true
DJANGO_ALLOWED_HOSTS=127.0.0.1,localhost
API_BASE_URL=http://127.0.0.1:8080
DJANGO_SECRET_KEY='CHAVE_DJANGO_GERADA'
~~~

**Para a demonstração, utilize `DB_USER=aluno` e `DB_PASSWORD='12345'`, conforme instrução do professor.** Não utilize `root/root` nem a senha vazia do notebook. O arquivo `.env.local` contém também segredos gerados especificamente para a VM e, por isso, continua fora do GitHub.

Gere as duas chaves na VM, em comandos separados:

~~~bash
python3 -c 'import base64,secrets; print(base64.b64encode(secrets.token_bytes(32)).decode())'
python3 -c 'import secrets; print(secrets.token_urlsafe(48))'
~~~

Coloque o primeiro resultado em `JWT_SECRET_BASE64` e o segundo em `DJANGO_SECRET_KEY`. Mantenha os valores estáveis enquanto o sistema estiver em uso. Proteja o arquivo:

~~~bash
chmod 600 .env.local
~~~

**Importante:** a senha do **RabbitMQ não precisa ser igual à senha do MySQL**. Confirme a conta do broker com o professor.

## 4. Carregar as variáveis em CADA terminal

Antes de executar cada serviço, na mesma pasta:

~~~bash
cd ~/BrunnoCar
set -a
source .env.local
set +a
mkdir -p IMG logs
~~~

Repita esse carregamento **em cada terminal novo**. Se alterou `.env.local`, encerre e reinicie os serviços para aplicar as alterações.

## 5. Criar o primeiro ADMIN (somente quando banco novo estiver vazio)

Um banco novo não possui usuários. A classe `AdminInitializer` permite criar o primeiro administrador, mas vem **desativada**.

Antes da **primeira** execução do backend, acrescente ao `.env.local`:

~~~dotenv
ADMIN_BOOTSTRAP_ENABLED=true
ADMIN_NOME='Administrador'
ADMIN_EMAIL='EMAIL_ADMIN_DA_DEMONSTRACAO'
ADMIN_SENHA='SENHA_FORTE_DEFINIDA_LOCALMENTE'
~~~

Inicie o backend conforme passo 6 e espere a mensagem de cadastro do administrador. **Depois que a conta ADMIN existir, pare o backend**, altere `ADMIN_BOOTSTRAP_ENABLED=false` e remova `ADMIN_SENHA` do arquivo local. Reinicie o backend. **Não ative bootstrap em banco que já tenha administrador sem antes verificar a situação.**

## 6. Iniciar o backend Java — terminal 1

~~~bash
cd ~/BrunnoCar
set -a; source .env.local; set +a
mkdir -p IMG logs
java -jar BrunnoCar-backend.jar --spring.profiles.active=deploy
~~~

Deixe o terminal aberto e teste em outro:

~~~bash
curl -i http://127.0.0.1:8080/carro
~~~

**Resposta esperada:** HTTP `200` com lista JSON de veículos (`[]` também é válido para catálogo vazio). Se falhar com erro JDBC, confira `DB_HOST`, `DB_NAME=brunno`, `DB_USER`, `DB_PASSWORD` e existência das tabelas.

## 7. Iniciar o microsserviço de auditoria — terminal 2

Primeiro confira que o RabbitMQ está operacional. Se o professor usa Docker, consulte o status do contêiner existente sem recriá-lo. Na VM Linux, a porta AMQP pode ser verificada com:

~~~bash
ss -lnt | grep ':5672'
~~~

Então:

~~~bash
cd ~/BrunnoCar
set -a; source .env.local; set +a
java -jar BrunnoCar-auditoria.jar
~~~

**Esperado:** conexão ao RabbitMQ em `127.0.0.1:5672`, consumo da fila `brunno` e mensagens `[AUDITORIA] Evento gravado` quando houver eventos. Não confunda **a senha MySQL do usuário aluno** com a credencial do RabbitMQ.

Se o broker **não estiver disponível**, não inicie o worker ainda; use `RABBITMQ_ENABLED=false` no ambiente do **backend**, reinicie-o e demonstre primeiro catálogo, login e agendamentos. Essa execução parcial **não valida auditoria**, que deverá ser testada depois.

## 8. Descompactar e iniciar o frontend Django — terminal 3

~~~bash
cd ~/BrunnoCar
mkdir -p frontend
unzip -o BrunnoCar-frontend.zip -d frontend
cd frontend
python3 -m venv .venv
.venv/bin/python -m pip install -r requirements.txt
~~~

Carregue as mesmas variáveis:

~~~bash
set -a; source ../.env.local; set +a
.venv/bin/python manage.py check
.venv/bin/python manage.py migrate
.venv/bin/python manage.py runserver 127.0.0.1:8000
~~~

O comando `migrate` cria apenas as tabelas de **sessão SQLite do Django**. Ele **não recria o MySQL**.

Abra, **no navegador dentro da própria VM**:

- **Página inicial:** http://127.0.0.1:8000/
- **Catálogo:** http://127.0.0.1:8000/veiculos/
- **Login:** http://127.0.0.1:8000/entrar/
- **Cadastro:** http://127.0.0.1:8000/cadastro/
- **Painel ADMIN:** http://127.0.0.1:8000/painel/
- **Test Drives:** http://127.0.0.1:8000/meus-agendamentos/

**Importante:** usar `DJANGO_DEBUG=true` e `runserver` aqui é **somente para uma demonstração restrita a localhost**. Não abra a porta 8000 ao público nem use isso como configuração de produção.

### Quando a VM não tem navegador gráfico

Se você acessa a EC2 por SSH e não existe navegador dentro da VM, `localhost` do seu notebook é **diferente** de `localhost` da EC2. Use um túnel SSH autorizado, por exemplo:

~~~bash
ssh -L 8000:127.0.0.1:8000 USUARIO@HOST_EC2
~~~

Após conectar, abra `http://127.0.0.1:8000` no **notebook**. Não precisa abrir a porta 8000 no Security Group para esse túnel.

## 9. Teste final da integração

No navegador:

1. Confira catálogo e login.
2. Faça login com usuário ADMIN (criado no passo 5, se necessário).
3. Cadastre um veículo com fotografia; faça uma operação que gere auditoria.
4. Faça login de CLIENTE; agende e cancele um Test Drive.
5. Confira a fila `brunno` e a saída do terminal do microsserviço.

No MySQL:

~~~bash
mysql -h 127.0.0.1 -u aluno -p -D brunno -e \
"SELECT id, entidade, acao, usuario_nome, detalhes, data_hora FROM log_operacao ORDER BY id DESC LIMIT 10;"
~~~

O resultado deve conter eventos **gerados por operações realizadas na VM**. Mensagens de teste anteriores não substituem essa validação.

---

# PARTE B — Se a máquina AWS for Windows (PowerShell)

Neste caso, extraia os arquivos em uma pasta, por exemplo `C:\BrunnoCar`, e abra **três janelas do PowerShell**.

## B1. Conferir MySQL aluno e importar o SQL

Verifique se o MySQL está acessível:

~~~powershell
Test-NetConnection 127.0.0.1 -Port 3306
~~~

Se for XAMPP, use o executável diretamente:

~~~powershell
& "C:\xampp\mysql\bin\mysql.exe" -h 127.0.0.1 -P 3306 -u aluno -p -e "SHOW DATABASES LIKE 'brunno';"
~~~

Digite **`12345`** para a conta MySQL `aluno`. Se não for XAMPP, use o caminho correto para `mysql.exe`.

Para importar o arquivo, a opção mais simples no Windows é abrir **phpMyAdmin**, acessar a seção **Importar** e selecionar `schema_brunno.sql`. Se o banco já existir e contiver tabelas, confira seu conteúdo **antes de importar**. Se o usuário não tiver permissão de criação, solicite-a ao professor.

## B2. Preparar as variáveis num arquivo privado

Crie `C:\BrunnoCar\.env.local` com os mesmos campos da seção **A3** (`DB_NAME=brunno`, usuário/senha do MySQL, JWT, RabbitMQ e Django).

Em **cada janela PowerShell**, carregue as configurações:

~~~powershell
Set-Location C:\BrunnoCar
Get-Content .\.env.local | ForEach-Object {
    $linha = $_.Trim()
    if ($linha -and -not $linha.StartsWith("#")) {
        $partes = $linha -split "=", 2
        $nome = $partes[0].Trim()
        $valor = $partes[1].Trim().Trim("'").Trim('"')
        [Environment]::SetEnvironmentVariable($nome, $valor, "Process")
    }
}
~~~

Esse carregamento simples é adequado ao modelo do arquivo. Evite colocar senhas com aspas internas na configuração; nesses casos, ajuste o formato antes de executar.

## B3. Backend — janela 1

~~~powershell
Set-Location C:\BrunnoCar
New-Item -ItemType Directory -Force IMG,logs | Out-Null
java -jar .\BrunnoCar-backend.jar --spring.profiles.active=deploy
~~~

## B4. Auditoria — janela 2

~~~powershell
Set-Location C:\BrunnoCar
Test-NetConnection 127.0.0.1 -Port 5672
java -jar .\BrunnoCar-auditoria.jar
~~~

Se a porta 5672 não responder ou faltarem credenciais RabbitMQ, resolva isso **antes** de iniciar o worker.

## B5. Django — janela 3

~~~powershell
Set-Location C:\BrunnoCar
Expand-Archive .\BrunnoCar-frontend.zip -DestinationPath .\frontend -Force
Set-Location .\frontend
py -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe manage.py check
.\.venv\Scripts\python.exe manage.py migrate
.\.venv\Scripts\python.exe manage.py runserver 127.0.0.1:8000
~~~

O Django precisa herdar as variáveis carregadas na **janela 3** no passo **B2**, antes de entrar na pasta `frontend`.

Acesse **http://127.0.0.1:8000/** no navegador da VM.

---

## Problemas mais prováveis e soluções rápidas

| Sintoma | Verificar |
| --- | --- |
| `mysql` não reconhecido | Caminho do executável, por exemplo `C:\xampp\mysql\bin\mysql.exe` |
| `Access denied for user 'aluno'` | Testar a senha de laboratório `12345`, conferir host/permissões e consultar o professor se persistir; não redefinir senhas do servidor compartilhado |
| `Unknown database 'brunno'` | Criar/importar `schema_brunno.sql` com permissão |
| `Schema-validation: missing table` | Conferir se importou o SQL no banco `brunno` |
| `CannotGetJdbcConnectionException` | Banco ativo, senha MySQL, host, porta e DB_NAME |
| `Connection refused: 5672` | Broker RabbitMQ ativo, porta e credenciais próprias |
| RabbitMQ funciona, mas não há logs | Confirmar `RABBITMQ_ENABLED=true` no backend, worker independente ativo e mesma fila |
| Backend não abre | Java 17, logs do Spring Boot, porta 8080 livre |
| Django não carrega catálogo | Backend deve responder em `127.0.0.1:8080/carro`; conferir API_BASE_URL |
| Django gera `DisallowedHost` | DJANGO_ALLOWED_HOSTS deve conter o host usado no navegador |
| Login não mantém sessão | Em localhost temporário usar `DJANGO_DEBUG=true`; em produção requer HTTPS |
| Login ADMIN inexistente | Criar o primeiro ADMIN pelo bootstrap, somente em banco novo |

## Checklist de entrega

- [ ] Arquivos JAR, ZIP e SQL extraídos na VM.
- [ ] MySQL acessível e conta de acesso confirmada.
- [ ] Banco `brunno` e quatro tabelas confirmados.
- [ ] Configuração privada `.env.local` criada (sem commit).
- [ ] Administrador existente ou criado por bootstrap inicial.
- [ ] Backend respondendo em `http://127.0.0.1:8080/carro`.
- [ ] RabbitMQ funcionando e worker consumindo `brunno`.
- [ ] Django exibindo `http://127.0.0.1:8000/`.
- [ ] Test Drive e auditoria validados no banco.
- [ ] Evidências e prints da execução guardados sem senhas.

**Segurança:** não publique `.env.local`, nem abra MySQL/RabbitMQ para acesso público. Use a conta `aluno` indicada pelo professor; não há necessidade de tentar root/root. Para demonstração restrita a localhost, configure as aplicações somente nos endereços de loopback.
