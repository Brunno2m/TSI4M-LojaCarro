"""Testes Django: sessões, autorização, formulários e integração HTTP simulada."""
from datetime import timedelta
from unittest.mock import patch

from django.test import Client, TestCase
from django.urls import reverse
from django.utils import timezone

from . import api

ADMIN = {"id": 1, "nome": "Administrador", "email": "admin@exemplo.com", "perfil": "ADMIN"}
CLIENTE = {"id": 3, "nome": "Cliente Teste", "email": "cliente@exemplo.com", "perfil": "CLIENTE"}
CARRO = {"id": 6, "marca": "Ford", "modelo": "Edge", "situacao": "DISPONIVEL"}


def futuro():
    return (timezone.localtime() + timedelta(days=3)).strftime("%Y-%m-%dT%H:%M")


class AgendamentoDjangoTests(TestCase):
    def entrar(self, usuario=CLIENTE, cliente=None):
        c = cliente or self.client
        s = c.session
        s["usuario"] = usuario
        s["jwt"] = "jwt-teste"
        s.set_expiry(3600)
        s.save()
        c.cookies["sessionid"] = s.session_key
        return c

    def test_visitante_deve_entrar_para_agendar(self):
        resposta = self.client.get(reverse("catalogo:agendar", args=[6]))
        self.assertEqual(resposta.status_code, 302)
        self.assertIn("/entrar/", resposta["Location"])

    @patch("catalogo.views_agendamentos.api.buscar_veiculo")
    def test_admin_nao_pode_agendar(self, buscar):
        self.entrar(ADMIN)
        resposta = self.client.get(reverse("catalogo:agendar", args=[6]))
        self.assertEqual(resposta.status_code, 403)
        buscar.assert_not_called()

    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_cliente_visualiza_formulario(self, buscar):
        self.entrar()
        self.assertContains(self.client.get(reverse("catalogo:agendar", args=[6])), "Agendar Ford Edge")

    @patch("catalogo.views_agendamentos.agendamentos_api.disponibilidade", return_value={"disponivel": True, "motivo": "LIVRE"})
    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_horario_livre_mostra_confirmacao(self, buscar, consultar):
        self.entrar()
        resposta = self.client.get(reverse("catalogo:agendar", args=[6]), {"inicio": futuro()})
        self.assertContains(resposta, "Confirmar agendamento")
        consultar.assert_called_once()

    @patch("catalogo.views_agendamentos.agendamentos_api.disponibilidade", return_value={"disponivel": False, "motivo": "HORARIO_OCUPADO"})
    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_horario_ocupado_oculta_confirmacao(self, buscar, consultar):
        self.entrar()
        resposta = self.client.get(reverse("catalogo:agendar", args=[6]), {"inicio": futuro()})
        self.assertContains(resposta, "já possui Test Drive")
        self.assertNotContains(resposta, "Confirmar agendamento")

    @patch("catalogo.views_agendamentos.agendamentos_api.agendar", return_value={"id": 2, "status": "CONFIRMADO"})
    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_cliente_cria_agendamento_via_backend(self, buscar, agendar):
        self.entrar()
        resposta = self.client.post(reverse("catalogo:agendar", args=[6]), {"inicio": futuro()})
        self.assertRedirects(resposta, reverse("catalogo:meus_agendamentos"), fetch_redirect_response=False)
        self.assertEqual(agendar.call_args.args[0], "jwt-teste")
        self.assertEqual(agendar.call_args.args[1], 6)

    @patch("catalogo.views_agendamentos.agendamentos_api.agendar", side_effect=api.ErroAPI(409))
    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_conflito_mostra_erro_sem_criar(self, buscar, agendar):
        self.entrar()
        resposta = self.client.post(reverse("catalogo:agendar", args=[6]), {"inicio": futuro()})
        self.assertContains(resposta, "O horário foi ocupado")

    @patch("catalogo.views_agendamentos.agendamentos_api.agendar")
    @patch("catalogo.views_agendamentos.api.buscar_veiculo", return_value=CARRO)
    def test_data_passada_rejeitada_no_formulario(self, buscar, agendar):
        self.entrar()
        self.assertContains(self.client.post(reverse("catalogo:agendar", args=[6]), {"inicio": "2020-01-01T10:00"}), "futuros")
        agendar.assert_not_called()

    @patch("catalogo.views_agendamentos.agendamentos_api.meus", return_value=[])
    def test_cliente_consulta_proprios_agendamentos(self, listar):
        self.entrar()
        self.assertContains(self.client.get(reverse("catalogo:meus_agendamentos")), "Você ainda não possui agendamentos")
        listar.assert_called_once_with("jwt-teste")

    @patch("catalogo.views_agendamentos.agendamentos_api.cancelar", return_value={"id": 1, "status": "CANCELADO"})
    def test_cliente_cancela_via_post(self, cancelar):
        self.entrar()
        resp = self.client.post(reverse("catalogo:cancelar_agendamento", args=[1]))
        self.assertRedirects(resp, reverse("catalogo:meus_agendamentos"), fetch_redirect_response=False)
        cancelar.assert_called_once_with("jwt-teste", 1)

    @patch("catalogo.views_agendamentos.agendamentos_api.cancelar")
    def test_cancelamento_por_get_e_bloqueado(self, cancelar):
        self.entrar()
        self.assertEqual(self.client.get(reverse("catalogo:cancelar_agendamento", args=[1])).status_code, 405)
        cancelar.assert_not_called()

    @patch("catalogo.views_agendamentos.agendamentos_api.listar_admin", return_value=[])
    def test_cliente_nao_acessa_agenda_admin(self, listar):
        self.entrar()
        self.assertEqual(self.client.get(reverse("catalogo:painel_agendamentos")).status_code, 403)
        listar.assert_not_called()

    @patch("catalogo.views_agendamentos.agendamentos_api.listar_admin", return_value=[])
    def test_admin_filtra_por_data_e_veiculo(self, listar):
        self.entrar(ADMIN)
        resposta = self.client.get(reverse("catalogo:painel_agendamentos"), {"data": "2026-12-01", "carroId": "6"})
        self.assertContains(resposta, "Nenhum agendamento encontrado")
        listar.assert_called_once_with("jwt-teste", data="2026-12-01", carro_id=6)

    @patch("catalogo.views_agendamentos.agendamentos_api.iniciar", return_value={"status": "EM_ANDAMENTO"})
    def test_admin_inicia_por_post(self, iniciar):
        self.entrar(ADMIN)
        resposta = self.client.post(reverse("catalogo:painel_acao_agendamento", args=[1, "iniciar"]))
        self.assertRedirects(resposta, reverse("catalogo:painel_agendamentos"), fetch_redirect_response=False)
        iniciar.assert_called_once_with("jwt-teste", 1)

    @patch("catalogo.views_agendamentos.agendamentos_api.concluir", return_value={"status": "REALIZADO"})
    def test_admin_conclui_por_post(self, concluir):
        self.entrar(ADMIN)
        resposta = self.client.post(reverse("catalogo:painel_acao_agendamento", args=[1, "concluir"]))
        self.assertRedirects(resposta, reverse("catalogo:painel_agendamentos"), fetch_redirect_response=False)
        concluir.assert_called_once_with("jwt-teste", 1)

    @patch("catalogo.views_agendamentos.agendamentos_api.iniciar")
    def test_cliente_nao_inicia_agendamento(self, iniciar):
        self.entrar()
        resp = self.client.post(reverse("catalogo:painel_acao_agendamento", args=[1, "iniciar"]))
        self.assertEqual(resp.status_code, 403)
        iniciar.assert_not_called()

    @patch("catalogo.views_agendamentos.agendamentos_api.cancelar")
    def test_cancelamento_exige_csrf(self, cancelar):
        c = Client(enforce_csrf_checks=True)
        self.entrar(cliente=c)
        resposta = c.post(reverse("catalogo:cancelar_agendamento", args=[1]))
        self.assertEqual(resposta.status_code, 403)
        cancelar.assert_not_called()
