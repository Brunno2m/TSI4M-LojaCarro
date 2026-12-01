"""Interface de Test Drive; autenticação JWT permanece no backend Java."""
from datetime import datetime
from functools import wraps
from urllib.parse import urlencode

from django.shortcuts import redirect, render
from django.urls import reverse
from django.utils import timezone
from django.views.decorators.http import require_GET, require_POST, require_http_methods

from . import api, agendamentos_api
from .forms_agendamentos import AgendamentoForm
from .views import _acao_protegida, _erro, _somente_admin


MOTIVOS = {
    "LIVRE": "Horário disponível. Confirme para reservar.",
    "DATA_PASSADA": "Este horário já passou. Selecione uma data futura.",
    "HORARIO_OCUPADO": "O veículo já possui Test Drive nesse horário.",
    "LOJA_FECHADA_NESTE_DIA": "A loja não atende nesse dia.",
    "FORA_DO_HORARIO_DE_FUNCIONAMENTO": "O horário escolhido está fora do expediente.",
    "VEICULO_INDISPONIVEL": "Esse veículo não está disponível para Test Drive.",
}


def _somente_cliente(funcao):
    @wraps(funcao)
    def protegido(request, *args, **kwargs):
        usuario = request.session.get("usuario")
        if not usuario or not request.session.get("jwt"):
            return redirect(reverse("catalogo:entrar") + "?" + urlencode({"next": request.get_full_path()}))
        if usuario.get("perfil") != "CLIENTE":
            return _erro(request, "Acesso negado", "Somente clientes podem agendar Test Drive.", 403)
        return funcao(request, *args, **kwargs)
    return protegido


def _exibir_horario(valor):
    if not valor:
        return "—"
    try:
        return datetime.fromisoformat(valor).strftime("%d/%m/%Y às %H:%M")
    except (TypeError, ValueError):
        return str(valor)


def _apresentar(dados):
    saida = []
    agora = timezone.localtime().replace(tzinfo=None)
    for registro in dados:
        item = dict(registro)
        item["inicio_formatado"] = _exibir_horario(item.get("inicio"))
        item["fim_formatado"] = _exibir_horario(item.get("fim"))
        item["cancelado_formatado"] = _exibir_horario(item.get("canceladoEm"))
        try:
            futuro = datetime.fromisoformat(item["inicio"]) > agora
        except (KeyError, ValueError, TypeError):
            futuro = False
        item["pode_cancelar"] = item.get("status") == "CONFIRMADO" and futuro
        item["pode_iniciar"] = item.get("status") == "CONFIRMADO" and not futuro
        saida.append(item)
    return saida


@_somente_cliente
@require_http_methods(["GET", "POST"])
def agendar(request, carro_id):
    def processar():
        try:
            carro = api.buscar_veiculo(carro_id)
        except api.VeiculoNaoEncontrado:
            return _erro(request, "Veículo não encontrado", "Esse veículo não está disponível no catálogo.", 404)
        if carro.get("situacao") != "DISPONIVEL":
            return _erro(request, "Veículo indisponível", "Não é possível agendar um veículo vendido ou inativo.", 409)

        dados = request.POST if request.method == "POST" else (request.GET if "inicio" in request.GET else None)
        formulario = AgendamentoForm(dados)
        confirmar = False
        situacao = None
        if dados is not None and formulario.is_valid():
            inicio = formulario.inicio_api()
            if request.method == "POST":
                try:
                    agendamentos_api.agendar(request.session["jwt"], carro_id, inicio)
                except api.ErroAPI as erro:
                    if erro.status == 409:
                        formulario.add_error(None, "O horário foi ocupado ou o veículo ficou indisponível. Consulte novamente.")
                    elif erro.status in (400, 422):
                        formulario.add_error(None, "Horário inválido ou fora do expediente. Verifique os dados.")
                    else:
                        raise
                else:
                    return redirect("catalogo:meus_agendamentos")
            else:
                situacao = agendamentos_api.disponibilidade(carro_id, inicio)
                if not isinstance(situacao, dict) or not isinstance(situacao.get("disponivel"), bool):
                    raise api.ApiIndisponivel()
                confirmar = situacao["disponivel"]
                situacao["mensagem"] = MOTIVOS.get(situacao.get("motivo"), "Horário indisponível. Escolha outra data.")

        return render(request, "catalogo/agendar.html", {
            "carro": carro,
            "formulario": formulario,
            "disponibilidade": situacao,
            "pode_confirmar": confirmar,
            "inicio_api": formulario.inicio_api() if confirmar else "",
            "agora_local": timezone.localtime().strftime("%Y-%m-%dT%H:%M"),
        })
    return _acao_protegida(request, processar)


@_somente_cliente
@require_GET
def meus_agendamentos(request):
    def carregar():
        return render(request, "catalogo/meus_agendamentos.html", {
            "agendamentos": _apresentar(agendamentos_api.meus(request.session["jwt"]))
        })
    return _acao_protegida(request, carregar)


@_somente_cliente
@require_POST
def cancelar(request, agendamento_id):
    def executar():
        agendamentos_api.cancelar(request.session["jwt"], agendamento_id)
        return redirect("catalogo:meus_agendamentos")
    return _acao_protegida(request, executar)


@_somente_admin
@require_GET
def painel_agendamentos(request):
    def carregar():
        data = request.GET.get("data", "").strip()
        carro_id = request.GET.get("carroId", "").strip()
        if data:
            try:
                datetime.strptime(data, "%Y-%m-%d")
            except ValueError:
                return _erro(request, "Data inválida", "Informe uma data no formato AAAA-MM-DD.", 400)
        if carro_id and (not carro_id.isdecimal() or int(carro_id) <= 0):
            return _erro(request, "Veículo inválido", "Informe um ID de veículo válido.", 400)
        agendamentos = agendamentos_api.listar_admin(request.session["jwt"],
            data=data or None, carro_id=int(carro_id) if carro_id else None)
        return render(request, "catalogo/painel_agendamentos.html", {
            "agendamentos": _apresentar(agendamentos),
            "data_filtro": data, "carro_filtro": carro_id,
        })
    return _acao_protegida(request, carregar)


@_somente_admin
@require_POST
def painel_acao_agendamento(request, agendamento_id, acao):
    acoes = {
        "cancelar": agendamentos_api.cancelar,
        "iniciar": agendamentos_api.iniciar,
        "concluir": agendamentos_api.concluir,
    }
    if acao not in acoes:
        return _erro(request, "Operação inválida", "Ação não reconhecida.", 404)
    def executar():
        acoes[acao](request.session["jwt"], agendamento_id)
        return redirect("catalogo:painel_agendamentos")
    return _acao_protegida(request, executar)
