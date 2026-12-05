#!/usr/bin/env bash
# Para apenas os processos iniciados pelo launcher Brunno Car.
set -u
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
for name in django auditoria backend; do
  pidfile="$ROOT/logs/$name.pid"
  [[ -f "$pidfile" ]] || continue
  pid="$(cat "$pidfile")"
  [[ "$pid" =~ ^[0-9]+$ ]] || { echo "PID invalido: $pidfile"; continue; }
  cmd="$(ps -p "$pid" -o args= 2>/dev/null || true)"
  case "$name" in
    django) expected="manage.py";;
    auditoria) expected="BrunnoCar-auditoria.jar";;
    backend) expected="BrunnoCar-backend.jar";;
  esac
  if [[ "$cmd" == *"$expected"* ]]; then
    kill "$pid" 2>/dev/null || true
    echo "Parado: $name (PID $pid)"
  else
    echo "Nao parei PID $pid: processo diferente."
  fi
  rm -f "$pidfile"
done
