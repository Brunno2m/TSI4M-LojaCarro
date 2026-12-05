#!/usr/bin/env bash
# Brunno Car: iniciar backend, auditoria e Django apenas em localhost.
set -Eeuo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"
erro(){ printf '\nERRO: %s\n' "$*" >&2; exit 1; }
aviso(){ printf '\n[Brunno Car] %s\n' "$*"; }

for cmd in java python3 mysql unzip; do command -v "$cmd" >/dev/null || erro "Falta $cmd na VM. Instale com autorizacao do professor."; done
for f in BrunnoCar-backend.jar BrunnoCar-auditoria.jar BrunnoCar-frontend.zip schema_brunno.sql; do
  [[ -f "$f" ]] || erro "Arquivo $f nao encontrado. Extraia o pacote completo."
done
mkdir -p logs IMG

# Configuracao inicial (apenas no diretório extraído; arquivo não vai para o GitHub).
if [[ ! -f .env.demo.local ]]; then
  aviso "Preparando primeiro uso. MySQL aluno/12345 conforme professor."
  JWT="$(python3 -c 'import base64,secrets;print(base64.b64encode(secrets.token_bytes(32)).decode())')"
  DJANGO="$(python3 -c 'import secrets;print(secrets.token_urlsafe(48))')"
  umask 077
  cat > .env.demo.local <<EOF
SERVER=deploy
BACKEND_BIND_HOST=127.0.0.1
SERVER_PORT=8080
DB_HOST=127.0.0.1
DB_PORT=3306
DB_NAME=brunno
DB_USER=aluno
DB_PASSWORD='12345'
JWT_SECRET_BASE64='$JWT'
ADMIN_BOOTSTRAP_ENABLED=false
IMAGENS_DIRETORIO=IMG
RABBITMQ_ENABLED=true
RABBITMQ_HOST=127.0.0.1
RABBITMQ_PORT=5672
RABBITMQ_USER=aluno
RABBITMQ_PASSWORD='12345'
RABBITMQ_QUEUE=brunno
RABBITMQ_RECEIVE_QUEUE=brunno
DJANGO_DEBUG=true
DJANGO_ALLOWED_HOSTS=127.0.0.1,localhost
DJANGO_SECRET_KEY='$DJANGO'
API_BASE_URL=http://127.0.0.1:8080
EOF
  chmod 600 .env.demo.local
  aviso "IMPORTANTE: RabbitMQ aluno/12345 e apenas valor inicial do laboratorio local. Se a VM tiver credenciais diferentes, edite .env.demo.local."
fi

set -a
source "$ROOT/.env.demo.local"
set +a
[[ "$DB_NAME" == "brunno" ]] || erro "Este iniciador requer DB_NAME=brunno."
[[ "$DJANGO_DEBUG" == "true" ]] || erro "Este iniciador e apenas para demonstracao local: DJANGO_DEBUG=true."
for p in 8080 8000; do
  if (echo > /dev/tcp/127.0.0.1/"$p") 2>/dev/null; then erro "Porta $p ocupada. Pare a demonstracao anterior."; fi
done

# Teste/criacao do banco com arquivo temporario para nao expor senha em argumentos.
CFG="$(mktemp)"
trap 'rm -f "$CFG"' EXIT
chmod 600 "$CFG"
printf '[client]\nhost=%s\nport=%s\nuser=%s\npassword=%s\n' "$DB_HOST" "$DB_PORT" "$DB_USER" "$DB_PASSWORD" > "$CFG"
mysql --defaults-extra-file="$CFG" -Nse 'SELECT 1' >/dev/null ||
  erro "Nao foi possivel acessar MySQL com usuario $DB_USER. Confira servico e senha."
EXISTE="$(mysql --defaults-extra-file="$CFG" -Nse "SELECT SCHEMA_NAME FROM INFORMATION_SCHEMA.SCHEMATA WHERE SCHEMA_NAME='brunno';")"
if [[ -z "$EXISTE" ]]; then
  aviso "Criando banco brunno e quatro tabelas..."
  mysql --defaults-extra-file="$CFG" < schema_brunno.sql ||
    erro "Sem permissao para criar banco/tabelas. Solicite privilegios ao professor."
else
  NUM="$(mysql --defaults-extra-file="$CFG" -Nse "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='brunno' AND TABLE_NAME IN ('usuario','carro','agendamento','log_operacao');")"
  if [[ "$NUM" == "0" ]]; then
    aviso "Banco brunno existe sem as tabelas; importando esquema..."
    mysql --defaults-extra-file="$CFG" < schema_brunno.sql || erro "Falha na importacao SQL."
  elif [[ "$NUM" != "4" ]]; then
    erro "Banco brunno parcialmente configurado ($NUM/4 tabelas). Nao alterei os dados."
  else
    aviso "Banco brunno e as quatro tabelas encontrados."
  fi
fi

# Se o banco for novo, permite cadastrar um ADMIN, apenas neste inicio.
NUM_USUARIOS="$(mysql --defaults-extra-file="$CFG" -Nse "SELECT COUNT(*) FROM brunno.usuario;")"
if [[ "$NUM_USUARIOS" == "0" && -t 0 ]]; then
  printf '\nBanco sem usuarios. E-mail do primeiro ADMIN (Enter para pular): '
  read -r EMAIL_ADMIN
  if [[ -n "$EMAIL_ADMIN" ]]; then
    printf 'Senha do ADMIN (min. 8 caracteres): '
    read -rs SENHA_ADMIN; printf '\n'
    [[ "${#SENHA_ADMIN}" -ge 8 ]] || erro "Senha ADMIN deve ter 8+ caracteres."
    export ADMIN_BOOTSTRAP_ENABLED=true ADMIN_NOME=Administrador
    export ADMIN_EMAIL="$EMAIL_ADMIN" ADMIN_SENHA="$SENHA_ADMIN"
  fi
fi
rm -f "$CFG"
trap - EXIT

if [[ ! -f frontend/manage.py ]]; then mkdir -p frontend; unzip -oq BrunnoCar-frontend.zip -d frontend; fi
if [[ ! -x frontend/.venv/bin/python ]]; then
  aviso "Criando ambiente virtual Python..."
  python3 -m venv frontend/.venv || erro "python3-venv nao disponivel."
fi
if ! frontend/.venv/bin/python -c 'import django,requests' >/dev/null 2>&1; then
  aviso "Instalando dependencias Django (internet necessaria no primeiro uso)..."
  frontend/.venv/bin/python -m pip install -r frontend/requirements.txt || erro "Erro no pip."
fi
(cd frontend && .venv/bin/python manage.py migrate --noinput) || erro "Erro nas sessoes Django."

AUDITORIA=true
if [[ "${RABBITMQ_ENABLED:-false}" != "true" ]] || ! (echo > /dev/tcp/"${RABBITMQ_HOST:-127.0.0.1}"/"${RABBITMQ_PORT:-5672}") 2>/dev/null; then
  AUDITORIA=false
  export RABBITMQ_ENABLED=false
  aviso "RabbitMQ indisponivel ou desativado: abrindo site sem gravacao de auditoria."
fi

nohup java -jar "$ROOT/BrunnoCar-backend.jar" --spring.profiles.active=deploy > logs/backend.log 2>&1 &
echo $! > logs/backend.pid
if [[ "$AUDITORIA" == true ]]; then
  nohup java -jar "$ROOT/BrunnoCar-auditoria.jar" > logs/auditoria-worker.log 2>&1 &
  echo $! > logs/auditoria.pid
else rm -f logs/auditoria.pid; fi
(
  cd frontend
  nohup .venv/bin/python manage.py runserver 127.0.0.1:8000 --noreload > "$ROOT/logs/django.log" 2>&1 &
  echo $! > "$ROOT/logs/django.pid"
)
printf '\nBRUNNO CAR — PROCESSOS INICIADOS\n'
printf 'Site:     http://127.0.0.1:8000/\n'
printf 'API:      http://127.0.0.1:8080/carro\n'
printf 'Logs:     %s/logs/\n' "$ROOT"
printf 'Encerrar: bash PARAR_DEMO_LINUX.sh\n'
printf 'Se o site nao abrir, consulte os logs. Usuario RabbitMQ pode requerer ajuste.\n'
