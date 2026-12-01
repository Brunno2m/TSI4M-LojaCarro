"""Testes Selenium E2E para a Brunno Car — executar separadamente de manage.py test.

Requer Django e Spring Boot ativos, Chrome ou Edge e contas dedicadas de teste.
Nenhuma credencial e armazenada neste arquivo. Os agendamentos criados durante os
cenarios sao cancelados no final, sempre que possivel.
"""

import os
import re
import time
import unittest
from datetime import datetime, timedelta
from pathlib import Path
from urllib.error import URLError
from urllib.request import urlopen

from selenium import webdriver
from selenium.common.exceptions import TimeoutException, WebDriverException
from selenium.webdriver.common.by import By
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.support.ui import WebDriverWait


BASE_URL = os.getenv("E2E_BASE_URL", "http://127.0.0.1:8000").rstrip("/")
CARRO_ID = int(os.getenv("E2E_CARRO_ID", "6"))
BROWSER = os.getenv("E2E_BROWSER", "chrome").strip().lower()
HEADLESS = os.getenv("E2E_HEADLESS", "0").strip() == "1"
SCREENSHOT_ALL = os.getenv("E2E_SCREENSHOT_ALL", "0").strip() == "1"
REPORTS = Path(__file__).resolve().parent.parent / "evidencias_selenium"
WAIT_SECONDS = 15


DEMO = os.getenv("E2E_DEMO", "0").strip() == "1"
STEP_DELAY = max(0.0, float(os.getenv("E2E_STEP_DELAY", "2" if DEMO else "0")))
FINAL_DELAY = max(0.0, float(os.getenv("E2E_FINAL_DELAY", "6" if DEMO else "0")))
SCREENSHOT_STEPS = os.getenv("E2E_SCREENSHOT_STEPS", "0").strip() == "1"


def _novo_navegador():
    if BROWSER == "edge":
        options = webdriver.EdgeOptions()
        if HEADLESS:
            options.add_argument("--headless=new")
        navegador = webdriver.Edge(options=options)
    elif BROWSER == "chrome":
        options = webdriver.ChromeOptions()
        if HEADLESS:
            options.add_argument("--headless=new")
        navegador = webdriver.Chrome(options=options)
    else:
        raise ValueError("E2E_BROWSER deve ser 'chrome' ou 'edge'.")
    navegador.set_window_size(1440, 950)
    navegador.set_page_load_timeout(30)
    return navegador


def _horarios_candidatos():
    """Horarios em dias uteis e no expediente padrao, sem depender de data fixa."""
    agora = datetime.now()
    horario_horas = [(10, 0), (11, 0), (14, 0), (15, 0), (16, 0)]
    total = 0
    for delta in range(3, 23):
        dia = agora + timedelta(days=delta)
        if dia.weekday() >= 5:  # ignora sabado e domingo
            continue
        for hora, minuto in horario_horas:
            yield dia.replace(hour=hora, minute=minuto, second=0, microsecond=0)
            total += 1
            if total >= 30:
                return


class BrunnoCarSeleniumTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        # Verificacao antecipada para evitar erros confusos de WebDriver.
        try:
            with urlopen(BASE_URL + "/", timeout=8) as resposta:
                if resposta.status >= 500:
                    raise RuntimeError(f"Django retornou HTTP {resposta.status} em {BASE_URL}")
        except (URLError, TimeoutError) as erro:
            raise RuntimeError(
                f"Django nao respondeu em {BASE_URL}. Inicie Spring Boot (8080) "
                "e Django (8000) antes dos testes Selenium."
            ) from erro

    def setUp(self):
        self._numero_passo = 0
        print(f"\n{'='*70}\nCENARIO: {self._testMethodName}\n{'='*70}", flush=True)
        try:
            self.browser = _novo_navegador()
        except WebDriverException as erro:
            self.fail(
                "Nao foi possivel iniciar o Chrome/Edge. Confirme a instalacao do navegador "
                "e do Selenium atualizado. Detalhe: " + str(erro)
            )
        self.wait = WebDriverWait(self.browser, WAIT_SECONDS)
        self._falha_detalhe = None

    def tearDown(self):
        if DEMO and self._numero_passo and FINAL_DELAY:
            print(f"    [FIM] Navegador aberto por mais {FINAL_DELAY:g}s para visualizacao.", flush=True)
            time.sleep(FINAL_DELAY)
        try:
            # Captura os erros e, opcionalmente, todos os testes para evidencias.
            if SCREENSHOT_ALL or self._teste_falhou():
                REPORTS.mkdir(parents=True, exist_ok=True)
                nome = re.sub(r"[^a-zA-Z0-9_-]", "_", self._testMethodName)
                situacao = "FALHA" if self._teste_falhou() else "OK"
                self.browser.save_screenshot(str(REPORTS / f"{nome}_{situacao}.png"))
        except Exception as erro:
            print(f"Aviso: nao foi possivel salvar screenshot: {erro}")
        finally:
            self.browser.quit()

    def _passo(self, mensagem, browser=None):
        """Anuncia cada etapa e, no modo demo, permite observar o navegador."""
        self._numero_passo += 1
        print(f"    [{self._numero_passo:02d}] {mensagem}", flush=True)
        if SCREENSHOT_STEPS:
            try:
                REPORTS.mkdir(parents=True, exist_ok=True)
                nome = re.sub(r"[^a-zA-Z0-9_-]", "_", self._testMethodName)
                navegador = browser or self.browser
                navegador.save_screenshot(str(REPORTS / f"{nome}_passo_{self._numero_passo:02d}.png"))
            except (OSError, WebDriverException) as erro:
                print(f"        Aviso ao salvar evidencia da etapa: {erro}", flush=True)
        if DEMO and STEP_DELAY:
            time.sleep(STEP_DELAY)

    def _teste_falhou(self):
        result = getattr(self, "_outcome", None)
        if result is None or result.result is None:
            return False
        return any(item[0] is self for item in result.result.failures + result.result.errors)

    def _ir(self, caminho):
        self.browser.get(BASE_URL + caminho)
        self.wait.until(EC.presence_of_element_located((By.TAG_NAME, "body")))
        self._passo(f"Pagina carregada: {caminho}")

    def _requer_cliente(self):
        email = os.getenv("E2E_CLIENT_EMAIL", "").strip()
        senha = os.getenv("E2E_CLIENT_PASSWORD", "")
        if not email or not senha:
            self.skipTest("Defina E2E_CLIENT_EMAIL e E2E_CLIENT_PASSWORD com uma conta CLIENTE de teste.")
        return email, senha

    def _requer_admin(self):
        email = os.getenv("E2E_ADMIN_EMAIL", "").strip()
        senha = os.getenv("E2E_ADMIN_PASSWORD", "")
        if not email or not senha:
            self.skipTest("Defina E2E_ADMIN_EMAIL e E2E_ADMIN_PASSWORD com uma conta ADMIN de teste.")
        return email, senha

    def _login(self, email, senha, browser=None):
        navegador = browser or self.browser
        esperar = WebDriverWait(navegador, WAIT_SECONDS)
        navegador.get(BASE_URL + "/entrar/")
        self._passo("Abriu a pagina de login", browser=navegador)
        esperar.until(EC.visibility_of_element_located((By.ID, "id_email"))).send_keys(email)
        navegador.find_element(By.ID, "id_senha").send_keys(senha)
        self._passo("Formulario de login preenchido com a conta de teste", browser=navegador)
        navegador.find_element(By.CSS_SELECTOR, "form[action$='/entrar/'] button[type='submit']").click()
        esperar.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".nav-sair button")))
        self.assertIn("Sair", navegador.page_source)
        self._passo("Login confirmado; usuario autenticado", browser=navegador)

    def _consultar_horario(self, inicio, browser=None):
        navegador = browser or self.browser
        esperar = WebDriverWait(navegador, WAIT_SECONDS)
        navegador.get(BASE_URL + f"/veiculos/{CARRO_ID}/agendar/")
        campo = esperar.until(EC.presence_of_element_located((By.ID, "id_inicio")))
        self._passo("Pagina do agendamento aberta", browser=navegador)
        # datetime-local possui comportamento de digitacao variavel no Windows.
        # O Selenium define o valor de entrada e submete o formulario real pelo navegador.
        navegador.execute_script(
            "arguments[0].value=arguments[1];"
            "arguments[0].dispatchEvent(new Event('input',{bubbles:true}));"
            "arguments[0].dispatchEvent(new Event('change',{bubbles:true}));",
            campo, inicio.strftime("%Y-%m-%dT%H:%M"),
        )
        self.assertEqual(campo.get_attribute("value"), inicio.strftime("%Y-%m-%dT%H:%M"))
        self._passo(f"Selecionou horario: {inicio:%d/%m/%Y %H:%M}", browser=navegador)
        navegador.find_element(By.CSS_SELECTOR, "form[method='get'] button[type='submit']").click()
        esperar.until(lambda d: "inicio=" in d.current_url)
        self._passo("Consultou disponibilidade no backend", browser=navegador)
        return bool(navegador.find_elements(By.XPATH, "//button[contains(normalize-space(.),'Confirmar agendamento')]"))

    def _ids_na_tabela(self, browser=None):
        """Devolve IDs exibidos na tabela, sem confundir reservas de mesmo horario."""
        navegador = browser or self.browser
        ids = set()
        for linha in navegador.find_elements(By.CSS_SELECTOR, ".tabela tbody tr"):
            celulas = linha.find_elements(By.TAG_NAME, "td")
            if celulas:
                correspondencia = re.fullmatch(r"#(\d+)", celulas[0].text.strip())
                if correspondencia:
                    ids.add(int(correspondencia.group(1)))
        return ids

    def _linha_por_id(self, agendamento_id, browser=None):
        """Encontra uma linha somente pelo identificador persistido no banco."""
        navegador = browser or self.browser
        for linha in navegador.find_elements(By.CSS_SELECTOR, ".tabela tbody tr"):
            celulas = linha.find_elements(By.TAG_NAME, "td")
            if celulas and celulas[0].text.strip() == f"#{agendamento_id}":
                return linha
        return None

    def _novo_agendamento_id(self, ids_antes, browser=None):
        """Identifica exatamente o registro criado por este teste."""
        navegador = browser or self.browser
        esperar = WebDriverWait(navegador, WAIT_SECONDS)
        esperar.until(lambda d: bool(self._ids_na_tabela(d) - ids_antes))
        novos = self._ids_na_tabela(navegador) - ids_antes
        self.assertEqual(
            len(novos), 1,
            f"Esperava um novo agendamento, mas encontrei IDs novos: {sorted(novos)}"
        )
        return novos.pop()

    def _cancelar_reserva_teste(self, agendamento_id, browser=None):
        """Cancela somente a reserva criada, nunca outra de mesmo horario."""
        navegador = browser or self.browser
        esperar = WebDriverWait(navegador, WAIT_SECONDS)
        navegador.get(BASE_URL + "/meus-agendamentos/")
        esperar.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".tabela tbody")))
        self._passo(f"Consultou Meus Test Drives para conferir a reserva #{agendamento_id}", browser=navegador)
        linha = self._linha_por_id(agendamento_id, navegador)
        if linha is None:
            return False
        celulas = linha.find_elements(By.TAG_NAME, "td")
        if len(celulas) < 5:
            return False
        if celulas[4].text.strip() == "CANCELADO":
            return True
        cancelar = linha.find_elements(By.XPATH, ".//button[contains(normalize-space(.),'Cancelar reserva')]")
        if not cancelar:
            return False
        self._passo(f"Solicitando cancelamento da reserva #{agendamento_id}", browser=navegador)
        cancelar[0].click()
        def cancelamento_concluido(d):
            alvo = self._linha_por_id(agendamento_id, d)
            if alvo is None:
                return False
            colunas = alvo.find_elements(By.TAG_NAME, "td")
            return len(colunas) >= 5 and colunas[4].text.strip() == "CANCELADO"
        esperar.until(cancelamento_concluido)
        self._passo(f"Reserva #{agendamento_id} cancelada e confirmada no navegador", browser=navegador)
        return True

    def _tentar_limpar_reserva(self, reserva_id, ids_antes=None, confirmou_clique=False):
        """Limpeza segura mesmo se a verificacao falhar logo apos o POST."""
        try:
            if reserva_id is None and confirmou_clique and ids_antes is not None:
                self.browser.get(BASE_URL + "/meus-agendamentos/")
                self.wait.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".tabela tbody")))
                ids_novos = self._ids_na_tabela() - ids_antes
                if len(ids_novos) == 1:
                    reserva_id = ids_novos.pop()
            if reserva_id is not None:
                if not self._cancelar_reserva_teste(reserva_id):
                    print(f"ATENCAO: confira e cancele manualmente a reserva #{reserva_id}.", flush=True)
            elif confirmou_clique:
                print("ATENCAO: o teste tentou reservar, mas nao identificou com seguranca o ID. Confira Meus Test Drives.", flush=True)
        except Exception as erro:
            print(f"ATENCAO: nao foi possivel limpar a reserva de teste #{reserva_id}: {erro}", flush=True)

    def test_01_identidade_visual_home(self):
        """Homepage mostra marca Brunno Car, logo compacta e links para login e cadastro."""
        self._ir("/")
        self.assertIn("Brunno Car", self.browser.title)
        logo = self.wait.until(EC.visibility_of_element_located((By.CSS_SELECTOR, ".marca-logo")))
        self.assertLessEqual(logo.size["width"], 60, "Logo do menu deveria ser compacta.")
        self.assertGreater(self.browser.execute_script("return arguments[0].naturalWidth", logo), 0)
        self._passo("Logo carregada e dentro do limite de tamanho")
        self.assertTrue(self.browser.find_element(By.CSS_SELECTOR, "a[href='/entrar/']").is_displayed())
        self.assertTrue(self.browser.find_element(By.CSS_SELECTOR, "a[href='/cadastro/']").is_displayed())

    def test_02_catalogo_e_detalhes_veiculo(self):
        """Consulta real ao Spring Boot pelo Django, lista e detalhes de veiculos."""
        self._ir("/veiculos/")
        self.wait.until(EC.presence_of_element_located((By.CSS_SELECTOR, ".cards .card")))
        self.assertGreater(len(self.browser.find_elements(By.CSS_SELECTOR, ".cards .card")), 0)
        self._ir(f"/veiculos/{CARRO_ID}/")
        self.assertTrue(self.browser.find_element(By.CSS_SELECTOR, ".detail-info h1").text.strip())
        self.assertIn("R$", self.browser.find_element(By.CSS_SELECTOR, ".preco.grande").text)
        self._passo("Catalogo, detalhes e preco do veiculo verificados")

    def test_03_visitante_redirecionado_para_login(self):
        """Sem autenticar, pagina de agendamento exige login."""
        self._ir(f"/veiculos/{CARRO_ID}/agendar/")
        self.wait.until(EC.url_contains("/entrar/"))
        self.assertIn("/entrar/", self.browser.current_url)
        self._passo("Visitante foi direcionado ao login")

    def test_04_cliente_consegue_entrar(self):
        """Login do cliente funciona no navegador e revela Meus Test Drives."""
        email, senha = self._requer_cliente()
        self._login(email, senha)
        self.assertTrue(self.browser.find_element(By.CSS_SELECTOR, "a[href='/meus-agendamentos/']").is_displayed())
        self._ir("/meus-agendamentos/")
        self.assertIn("Meus Test Drives", self.browser.find_element(By.TAG_NAME, "h1").text)
        self._passo("Area Meus Test Drives exibida corretamente")

    def test_05_agendar_cancelar_e_liberar(self):
        """Fluxo E2E: cria ID novo, confirma, cancela e libera horario."""
        email, senha = self._requer_cliente()
        self._login(email, senha)
        self._ir("/meus-agendamentos/")
        ids_antes = self._ids_na_tabela()
        self._passo(f"Registrou {len(ids_antes)} reserva(s) preexistente(s) para nao confundir historicos")
        reservado = None
        reserva_id = None
        cancelado = False
        confirmou_clique = False
        try:
            for inicio in _horarios_candidatos():
                if self._consultar_horario(inicio):
                    self._passo("Horario livre encontrado; confirmando reserva")
                    self.browser.find_element(
                        By.XPATH, "//button[contains(normalize-space(.),'Confirmar agendamento')]"
                    ).click()
                    confirmou_clique = True
                    self.wait.until(EC.url_contains("/meus-agendamentos/"))
                    self._passo("Reserva criada; verificando qual ID foi acrescentado")
                    reserva_id = self._novo_agendamento_id(ids_antes)
                    reservado = inicio
                    linha = self._linha_por_id(reserva_id)
                    self.assertIsNotNone(linha, f"Reserva #{reserva_id} nao apareceu na lista.")
                    colunas = linha.find_elements(By.TAG_NAME, "td")
                    self.assertEqual(colunas[4].text.strip(), "CONFIRMADO")
                    self.assertIn(inicio.strftime("%d/%m/%Y às %H:%M"), colunas[2].text)
                    self._passo(f"Nova reserva #{reserva_id} confirmada com o horario correto")
                    break
            self.assertIsNotNone(reservado, "Nenhum horario livre encontrado. Verifique veiculo/expediente.")
            cancelado = self._cancelar_reserva_teste(reserva_id)
            self.assertTrue(cancelado, f"Nao foi possivel cancelar a reserva #{reserva_id}.")
            self.assertTrue(self._consultar_horario(reservado), "Horario nao ficou livre apos cancelar.")
            self._passo(f"Horario liberado apos cancelar a reserva #{reserva_id}. Fluxo aprovado")
        finally:
            if not cancelado:
                self._tentar_limpar_reserva(reserva_id, ids_antes, confirmou_clique)

    def test_06_cliente_nao_acessa_painel_administrativo(self):
        """Um cliente autenticado nao consegue acessar area de administracao."""
        email, senha = self._requer_cliente()
        self._login(email, senha)
        self._ir("/painel/agendamentos/")
        self.assertIn("Acesso negado", self.browser.page_source)
        self._passo("Acesso indevido ao painel administrativo foi bloqueado")

    def test_07_administrador_consulta_e_filtra_agendamentos(self):
        """Administrador acessa o painel e filtra data e ID do veiculo."""
        email, senha = self._requer_admin()
        self._login(email, senha)
        self._ir("/painel/agendamentos/")
        self.assertIn("Agendamentos de Test Drive", self.browser.find_element(By.TAG_NAME, "h1").text)
        dia = (datetime.now() + timedelta(days=7)).strftime("%Y-%m-%d")
        campo_data = self.browser.find_element(By.ID, "filtro-data")
        self.browser.execute_script("arguments[0].value=arguments[1]", campo_data, dia)
        campo_carro = self.browser.find_element(By.ID, "filtro-carro")
        campo_carro.clear()
        campo_carro.send_keys(str(CARRO_ID))
        self.browser.find_element(By.XPATH, "//button[contains(normalize-space(.),'Aplicar filtros')]").click()
        self.wait.until(lambda d: "carroId=" in d.current_url)
        self.assertEqual(self.browser.find_element(By.ID, "filtro-carro").get_attribute("value"), str(CARRO_ID))
        self.assertEqual(self.browser.find_element(By.ID, "filtro-data").get_attribute("value"), dia)
        self._passo("Filtros administrativos aplicados corretamente")

    def test_08_conflito_entre_clientes_opcional(self):
        """Reserva do cliente A aparece como indisponivel ao cliente B."""
        email_a, senha_a = self._requer_cliente()
        email_b = os.getenv("E2E_CLIENTE2_EMAIL", "").strip()
        senha_b = os.getenv("E2E_CLIENTE2_PASSWORD", "")
        if not email_b or not senha_b:
            self.skipTest("Opcional: defina E2E_CLIENTE2_EMAIL e E2E_CLIENTE2_PASSWORD.")
        if email_a == email_b:
            self.skipTest("O segundo cliente precisa ser uma conta diferente da primeira.")
        self._login(email_a, senha_a)
        self._ir("/meus-agendamentos/")
        ids_antes = self._ids_na_tabela()
        navegador_b = None
        reservado = None
        reserva_id = None
        confirmou_clique = False
        try:
            for inicio in _horarios_candidatos():
                if self._consultar_horario(inicio):
                    self._passo("Horario livre encontrado; criando reserva do cliente A")
                    self.browser.find_element(
                        By.XPATH, "//button[contains(normalize-space(.),'Confirmar agendamento')]"
                    ).click()
                    confirmou_clique = True
                    self.wait.until(EC.url_contains("/meus-agendamentos/"))
                    reserva_id = self._novo_agendamento_id(ids_antes)
                    linha = self._linha_por_id(reserva_id)
                    self.assertIsNotNone(linha, f"Reserva #{reserva_id} nao apareceu na lista.")
                    self.assertEqual(linha.find_elements(By.TAG_NAME, "td")[4].text.strip(), "CONFIRMADO")
                    reservado = inicio
                    self._passo(f"Reserva #{reserva_id} confirmada para o cliente A")
                    break
            self.assertIsNotNone(reservado, "Nenhum horario livre para testar conflito.")
            navegador_b = _novo_navegador()
            self._login(email_b, senha_b, browser=navegador_b)
            self.assertFalse(self._consultar_horario(reservado, browser=navegador_b))
            self.assertIn("já possui Test Drive", navegador_b.page_source)
            self._passo("Segundo cliente recebeu aviso de horario ocupado", browser=navegador_b)
        finally:
            if navegador_b is not None:
                navegador_b.quit()
            if confirmou_clique:
                self._tentar_limpar_reserva(reserva_id, ids_antes, confirmou_clique)



if __name__ == "__main__":
    unittest.main(verbosity=2)
