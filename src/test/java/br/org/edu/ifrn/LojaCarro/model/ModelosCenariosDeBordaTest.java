package br.org.edu.ifrn.LojaCarro.model;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

/** Testa os valores derivados e caminhos de compatibilidade dos modelos. */
class ModelosCenariosDeBordaTest {

    @Test void registroDeLogSemCamposRecebeValoresPadrao() {
        LogOperacao log = new LogOperacao();
        log.setEntidade(null);
        log.setReferenciaId(null);
        log.setCarroId(40L);
        log.setDetalhes(null);
        log.setDataHora(null);
        log.setTipoOperacao("AUDITORIA");
        log.prepararPersistencia();
        assertEquals("CARRO", log.getEntidade());
        assertEquals(40L, log.getReferenciaId());
        assertEquals("Operação: AUDITORIA", log.getDetalhes());
        assertNotNull(log.getDataHora());
    }

    @Test void registroDeLogCarroCompletoPreservaReferenciaEValor() {
        LocalDateTime data = LocalDateTime.of(2027, 2, 1, 12, 0);
        LogOperacao log = new LogOperacao("VENDA", 9L, "Corolla", 2024,
                115000.0, 4L, "Admin", "ADMIN", data, "Veiculo vendido");
        assertEquals("VENDA", log.getTipoOperacao());
        assertEquals(9L, log.getCarroId());
        assertEquals(9L, log.getReferenciaId());
        assertEquals("Corolla", log.getCarroModelo());
        assertEquals(2024, log.getCarroAno());
        assertEquals(115000.0, log.getCarroPreco());
        assertEquals(115000.0, log.getValor());
        assertEquals(data, log.getDataHora());
        assertEquals("Veiculo vendido", log.getDetalhes());
    }

    @Test void dadosTransientesDeLogNaoAlteramReferenciaExplicita() {
        LogOperacao log = new LogOperacao();
        log.setReferenciaId(10L);
        log.setCarroId(20L);
        log.setValor(0.0);
        log.setCarroPreco(120000.0);
        log.setUsuarioId(2L);
        log.setUsuarioNome("Ana");
        log.setUsuarioCargo("CLIENTE");
        log.setPercentualComissao(2.0);
        log.setValorComissao(50.0);
        assertEquals(10L, log.getReferenciaId());
        assertEquals(0.0, log.getValor());
        assertEquals(2L, log.getUsuarioId());
        assertEquals("Ana", log.getUsuarioNome());
        assertEquals("CLIENTE", log.getUsuarioCargo());
        assertEquals(2.0, log.getPercentualComissao());
        assertEquals(50.0, log.getValorComissao());
    }

    @Test void agendamentoSemRelacoesMantemCamposDeExibicao() {
        TesteDrive t = new TesteDrive();
        t.setId(44L);
        t.setUsuarioId(5L);
        t.setClienteNome("Ana");
        t.setClienteTelefone("9988");
        t.setClienteCpf("111");
        t.setClienteCnh("222");
        t.setCarroId(9L);
        t.setCarroModelo("Edge");
        t.setVendedorResponsavel("Carlos");
        t.setObservacoes("Cliente chegou cedo");
        t.setStatus("CONFIRMADO");
        LocalDateTime inicio = LocalDateTime.of(2027, 3, 2, 10, 0);
        t.setDataHora(inicio);
        assertEquals(44L, t.getId());
        assertEquals(5L, t.getUsuarioId());
        assertEquals("Ana", t.getClienteNome());
        assertEquals("9988", t.getClienteTelefone());
        assertEquals("111", t.getClienteCpf());
        assertEquals("222", t.getClienteCnh());
        assertEquals(9L, t.getCarroId());
        assertEquals("Edge", t.getCarroModelo());
        assertEquals("Carlos", t.getVendedorResponsavel());
        assertEquals("Cliente chegou cedo", t.getObservacoes());
        assertEquals(inicio.plusMinutes(30), t.getFim());
    }

    @Test void usuarioPossuiConstrutoresCompativeisComLegado() {
        Usuario u = new Usuario(5L, "Cliente", "CLIENTE", "cliente@example.test", "HASH");
        assertEquals(5L, u.getId());
        assertEquals("Cliente", u.getNome());
        assertEquals("CLIENTE", u.getCargo());
        assertEquals("cliente@example.test", u.getLogin());
        assertEquals("HASH", u.getSenha());
        Usuario outro = new Usuario("Admin", "ADMIN", "admin@example.test", "HASH2");
        assertEquals("Admin", outro.getNome());
        outro.setAtivo(false);
        assertFalse(outro.getAtivo());
    }

    @Test void carroPossuiConstrutoresDeCompatibilidade() {
        Carro c = new Carro("Gol", 2018);
        assertEquals("Gol", c.getModelo());
        assertEquals(2018, c.getAno());
        assertEquals(0.0, c.getPreco());
        Carro c2 = new Carro("Corolla", 2024, 130000.0);
        assertEquals(130000.0, c2.getPreco());
        assertEquals("DISPONIVEL", c2.getSituacao());
    }
}
