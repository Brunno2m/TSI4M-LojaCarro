# Brunno Car — Preparação para a Semana 4 (AWS EC2)

## Escopo

Este kit prepara a entrega conforme as instruções do professor: **backend `.jar`**, **frontend Django `.zip`**, **banco MySQL individual `brunno`** e **RabbitMQ `localhost` no servidor**. O kit não contém executáveis compilados nem realiza deploy ou conexão com a AWS.

A configuração **não muda** o banco de desenvolvimento `carros`. Um perfil de implantação específico (`deploy`) usa o banco `brunno`.

## 1. Instalar os arquivos do kit

Extraia a pasta/arquivos deste ZIP **na raiz do repositório** `TSI4M-LojaCarro`.

Arquivos fornecidos:

- `src/main/resources/application-deploy.properties` — configuração de produção exclusivamente por variáveis de ambiente.
- `PREPARAR_DEPLOY_SEMANA4.ps1` — cria o JAR, o ZIP e uma cópia do SQL com banco `brunno`.
- `GUIA_SEMANA4_DEPLOY.md` — estas instruções.

O script altera **somente** o `<packaging>` do `pom.xml` de `war` para `jar` (faz um backup em `%TEMP%`). Para essa mudança entrar no Git, confira o diff e faça o commit depois que os testes passarem.

## 2. Preparar os artefatos no Windows

Na raiz do projeto:

```powershell
powershell -ExecutionPolicy Bypass -File .\PREPARAR_DEPLOY_SEMANA4.ps1
```

O script executa `mvnw.cmd clean package` **com testes** e grava o backend e o frontend em uma pasta ignorada pelo Git. Para gerar o JAR de auditoria independente, execute também `GERAR_AUDITORIA_JAR.ps1`: 

```text
target/deploy-brunno-car/
├── BrunnoCar-backend.jar
├── BrunnoCar-frontend.zip
├── BrunnoCar-auditoria.jar  # gerado pelo script separado
└── schema_brunno.sql
```

Se falhar, leia a saída do Maven e corrija antes de continuar. O artefato não deve ser entregue como validado sem `BUILD SUCCESS`.

## 3. Configuração prevista na EC2

A palavra `localhost` aponta para **a própria EC2**, e não para o Windows do aluno. Os serviços MySQL, RabbitMQ, Spring Boot e Django deverão estar instalados/rodando na mesma máquina ou nos endereços locais indicados pelo professor.

Para o Spring Boot, definir no **servidor**, fora do GitHub, as variáveis:

| Variável | Valor de exemplo | Observação |
|---|---|---|
| `DB_HOST` | `localhost` | MySQL da EC2 |
| `DB_PORT` | `3306` | Porta MySQL |
| `DB_NAME` | `brunno` | Banco individual |
| `DB_USER` | `aluno` | Usuário informado pelo professor |
| `DB_PASSWORD` | definir no servidor | Senha informada pelo professor |
| `JWT_SECRET_BASE64` | gerar segredo robusto | Deve codificar pelo menos 32 bytes |
| `RABBITMQ_ENABLED` | `true` | Após validar conexão e consumidor |
| `RABBITMQ_HOST` | `localhost` | Broker da EC2 |
| `RABBITMQ_PORT` | `5672` | AMQP |
| `RABBITMQ_USER` | `aluno` | Outra opção da turma: `admin` |
| `RABBITMQ_PASSWORD` | definir no servidor | Senha conforme usuário escolhido |
| `RABBITMQ_QUEUE` | `brunno` | Confirmar fila com professor |
| `RABBITMQ_RECEIVE_QUEUE` | `brunno` | Confirmar se deve ser a mesma |
| `ADMIN_BOOTSTRAP_ENABLED` | `false` | Não recriar admin existente |

> Atenção: algumas propriedades Spring usam `RABBITMQ_USERNAME`, enquanto as classes `Enviar`/`Receber` leem `RABBITMQ_USER`. Este perfil de deploy padroniza as propriedades Spring com `RABBITMQ_USER`. O código legado do consumidor também recebe `RABBITMQ_RECEIVE_QUEUE`.

Depois de importar o SQL e definir as variáveis:

```bash
mkdir -p IMG
java -jar BrunnoCar-backend.jar --spring.profiles.active=deploy
```

O SQL gerado `schema_brunno.sql` contém `CREATE DATABASE IF NOT EXISTS brunno`. **Se o banco já existe na instância do professor, prefira `deploy/SCHEMA_BRUNNO_SEM_CREATE_DATABASE.sql`**, que somente seleciona `brunno` e cria tabelas ausentes. Verifique permissões e faça backup antes de qualquer importação. **Não execute o script original `schema_carros_trabalho_final.sql` no servidor compartilhado.**

## 4. Frontend Django

O ZIP contém `catalogo/`, `config/`, `manage.py`, `requirements.txt` e, se existir, `README.md` da pasta frontend. Não inclui `.venv`, `db.sqlite3`, `.env`, imagens de teste ou segredos.

Na EC2 Linux, dentro da pasta onde o ZIP foi extraído:

```bash
python3 -m venv .venv
. .venv/bin/activate
python -m pip install -r requirements.txt
python -m pip install gunicorn
```

Configurar no servidor (valores ilustrativos):

```text
DJANGO_DEBUG=false
DJANGO_SECRET_KEY=<chave-secreta-do-servidor>
DJANGO_ALLOWED_HOSTS=<dominio-ou-ip-publico-da-ec2>,localhost,127.0.0.1
API_BASE_URL=http://127.0.0.1:8080
```

Depois:

```bash
python manage.py check --deploy
python manage.py migrate
python manage.py collectstatic --noinput
gunicorn config.wsgi:application --bind 127.0.0.1:8000
```

**Gunicorn deve ser usado atrás de um proxy reverso (por exemplo Nginx).** O servidor deve disponibilizar os arquivos `staticfiles` com Nginx e tratar HTTPS. O Django atual usa cookies `Secure` quando `DEBUG=false`: **sem HTTPS o login poderá não persistir**. Resolva o acesso HTTPS e o domínio antes da demonstração pública; `runserver` é apenas de desenvolvimento.

A pasta `IMG/` de fotos dos carros **não vai dentro do ZIP Django**: é armazenamento do backend Spring Boot e deve estar presente na EC2, preservando os caminhos relativos do banco. Não transfira fotografias contendo dados privados sem autorização.

## 5. Requisitos ainda pendentes antes de considerar a Semana 4 pronta

1. Verificar permissões administrativas e cliente com as contas de teste.
2. Remover os valores de senha padrão e IP antigo de RabbitMQ dos perfis de desenvolvimento, em uma mudança separada e testada.
3. **Microsserviço independente de logs implementado** em `auditoria-service/` e validado localmente; falta revalidar os eventos reais da aplicação na EC2. `Receber.java` permanece no backend por compatibilidade, porém desativado por padrão.
4. DER, arquitetura e endpoints documentados em `docs/DER.md`, `docs/ARQUITETURA.md` e `docs/API.md`. Relatório de cobertura: usar a medição aceita pelo professor, sem presumir novos resultados.
5. Implantar na EC2 do professor; registrar URL funcional e evidências da demonstração.
6. Revalidar testes Java, Django e Selenium após as alterações para produção.

## 6. Git

Na raiz do repositório:

```powershell
git status
git diff -- pom.xml
git add pom.xml src/main/resources/application-deploy.properties PREPARAR_DEPLOY_SEMANA4.ps1 GUIA_SEMANA4_DEPLOY.md
git commit -m "build: prepara deploy da Semana 4 com JAR e configuracao EC2"
git push origin TrabalhoFinal
```

Faça isso somente depois de confirmar `BUILD SUCCESS`, conferir que os arquivos estão corretos e que não há credenciais reais entre as alterações. O diretório `target/` já é ignorado pelo Git.

**Nota de ambiente:** os scripts `.ps1` de inicialização requerem senha MySQL não vazia para o servidor. Para teste local em `carros` com usuário `root` e senha vazia, inicie o JAR de auditoria manualmente com variáveis de ambiente conforme `docs/VALIDACAO_E_DEPLOY.md`. Não execute os scripts de EC2 apontando para `brunno` no notebook.

## 7. Segurança do ambiente compartilhado

As credenciais do laboratório são conhecidas da turma; **não as trate como senhas de produção**. O ideal é criar permissões limitadas para o banco de cada aluno e não abrir MySQL/RabbitMQ diretamente para a internet. Não cole segredos no README nem em commits.
