"""Chamadas de agendamento para o Spring Boot. Sem acesso direto ao MySQL."""
from urllib.parse import urlencode
from .api import _request, ApiIndisponivel, ErroAPI


def disponibilidade(carro_id, inicio):
    consulta = urlencode({"carroId": int(carro_id), "inicio": inicio})
    return _request("GET", f"/api/agendamentos/disponibilidade?{consulta}")


def agendar(token, carro_id, inicio):
    return _request("POST", "/api/agendamentos", token=token,
                    json_dados={"carroId": int(carro_id), "inicio": inicio})


def meus(token):
    dados = _request("GET", "/api/agendamentos/meus", token=token)
    if not isinstance(dados, list):
        raise ApiIndisponivel()
    return dados


def cancelar(token, agendamento_id):
    return _request("PATCH", f"/api/agendamentos/{int(agendamento_id)}/cancelar", token=token)


def listar_admin(token, *, data=None, carro_id=None):
    filtros = {}
    if data:
        filtros["data"] = data
    if carro_id:
        filtros["carroId"] = int(carro_id)
    consulta = f"?{urlencode(filtros)}" if filtros else ""
    dados = _request("GET", f"/api/agendamentos/admin{consulta}", token=token)
    if not isinstance(dados, list):
        raise ApiIndisponivel()
    return dados


def iniciar(token, agendamento_id):
    return _request("PATCH", f"/api/agendamentos/{int(agendamento_id)}/iniciar", token=token)


def concluir(token, agendamento_id):
    return _request("PATCH", f"/api/agendamentos/{int(agendamento_id)}/concluir", token=token)
