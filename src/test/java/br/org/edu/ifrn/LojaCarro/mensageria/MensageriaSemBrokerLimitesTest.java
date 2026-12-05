package br.org.edu.ifrn.LojaCarro.mensageria;

import br.org.edu.ifrn.LojaCarro.model.LogOperacao;
import br.org.edu.ifrn.LojaCarro.repository.LogOperacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Cenarios independentes de broker, executados na cobertura normal. */
class MensageriaSemBrokerLimitesTest {
    private final Receber receptor = new Receber();
    private LogOperacaoRepository repo;

    @BeforeEach void iniciar() {
        repo = mock(LogOperacaoRepository.class);
        receptor.setLogOperacaoRepository(repo);
    }
    @AfterEach void encerrar() { receptor.encerrarConsumidor(); }

    private LogOperacao receber(String mensagem) {
        when(repo.save(any(LogOperacao.class))).thenAnswer(c -> c.getArgument(0));
        Receber.salvarLogNoBanco(mensagem);
        var captor = ArgumentCaptor.forClass(LogOperacao.class);
        verify(repo).save(captor.capture());
        return captor.getValue();
    }

    @Test void textoLongoTruncaPelosPontosUnicode() {
        String nome = "😀".repeat(130);
        LogOperacao log = receber("{\"entidade\":\"" + "X".repeat(60) +
                "\",\"tipoOperacao\":\"" + "Z".repeat(60) +
                "\",\"usuarioNome\":\"" + nome + "\",\"msg\":\"Auditoria\"}");
        assertEquals(40, log.getEntidade().length());
        assertEquals(50, log.getTipoOperacao().length());
        assertEquals(120, log.getUsuarioNome().codePointCount(0, log.getUsuarioNome().length()));
        assertEquals("Auditoria", log.getDetalhes());
    }

    @Test void nomesAlternativosEIdsNumericosSaoInterpretados() {
        LogOperacao log = receber("{\"origem\":\"CARRO\",\"tipo_operacao\":\"ATUALIZACAO\",\"idCarro\":\"51\",\"userId\":\"5\",\"user\":\"Ana\",\"descricao\":\"Mudou\"}");
        assertEquals("CARRO", log.getEntidade());
        assertEquals("ATUALIZACAO", log.getTipoOperacao());
        assertEquals(51L, log.getReferenciaId());
        assertEquals(5L, log.getUsuarioId());
        assertEquals("Ana", log.getUsuarioNome());
    }

    @Test void validacoesDeCamposInvalidosMantemDefaults() {
        LogOperacao log = receber("{\"modulo\":null,\"tipo\":false,\"referencia_id\":\"invalido\",\"mensagem\":\"registrado\"}");
        assertEquals("CARRO", log.getEntidade());
        assertEquals("false", log.getTipoOperacao());
        assertNull(log.getReferenciaId());
    }

    @Test void calculaTaxasLegadasParaCargosConhecidos() {
        assertEquals(0.0, Receber.calcularTaxaPorCargo(null));
        assertEquals(0.03, Receber.calcularTaxaPorCargo(" vendedor "));
        assertEquals(0.02, Receber.calcularTaxaPorCargo("GERENTE"));
        assertEquals(0.01, Receber.calcularTaxaPorCargo("superusuario"));
        assertEquals(0.0, Receber.calcularTaxaPorCargo("CLIENTE"));
    }
}
