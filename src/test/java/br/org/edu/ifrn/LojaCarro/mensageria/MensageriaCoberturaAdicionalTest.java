package br.org.edu.ifrn.LojaCarro.mensageria;

import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.model.LogOperacao;
import br.org.edu.ifrn.LojaCarro.repository.LogOperacaoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Sem broker externo: valida transformacao e persistencia simulada dos eventos. */
@ExtendWith(MockitoExtension.class)
class MensageriaCoberturaAdicionalTest {
    @Mock LogOperacaoRepository repo;
    Receber receptor;
    @BeforeEach void preparar(){receptor=new Receber();receptor.setLogOperacaoRepository(repo);}
    @AfterEach void limpar(){receptor.setLogOperacaoRepository(null);}
    private LogOperacao receber(String mensagem) {
        when(repo.save(any(LogOperacao.class))).thenAnswer(i->i.getArgument(0));
        Receber.salvarLogNoBanco(mensagem);
        var captor=ArgumentCaptor.forClass(LogOperacao.class);
        verify(repo).save(captor.capture());
        return captor.getValue();
    }
    @Test void eventoDeTesteDriveMantemOperacaoECliente() {
        String dados="""
                {"entidade":"TESTE_DRIVE","acao":"CANCELAMENTO", "id":9,
                 "usuarioId":7,"usuarioNome":"Cliente","detalhes":"Cancelamento confirmado"}
                """;
        LogOperacao log=receber(dados);
        assertEquals("TESTE_DRIVE",log.getEntidade());
        assertEquals("CANCELAMENTO",log.getTipoOperacao());
        assertEquals(9L,log.getReferenciaId());
        assertEquals(7L,log.getUsuarioId());
        assertEquals("Cliente",log.getUsuarioNome());
    }
    @Test void eventoComCamposNulosUsaFallbackSeguro() {
        LogOperacao log=receber("{\"entidade\":null,\"operacao\":null,\"usuario\":\"\"}");
        assertEquals("CARRO",log.getEntidade());
        assertEquals("OPERACAO",log.getTipoOperacao());
        assertEquals("Dupla RabbitMQ",log.getUsuarioNome());
    }
    @Test void idsComTextoInvalidoNaoDerrubamConsumidor() {
        LogOperacao log=receber("{\"entidade\":\"CARRO\",\"id\":\"nao-numero\",\"usuarioId\":\"X\"}");
        assertNull(log.getReferenciaId());
        assertNull(log.getUsuarioId());
    }
    @Test void JSONInvalidoEhRejeitado() {
        assertThrows(IllegalArgumentException.class,()->Receber.salvarLogNoBanco("{invalido"));
        verifyNoInteractions(repo);
    }
    @Test void produtorCompativelConstruiDTODeAuditoriaSemBroker() {
        class Capturador extends Enviar {
            LogOperacaoDTO evento;
            @Override public void enviar(LogOperacaoDTO log) {evento=log;}
        }
        Capturador capturador=new Capturador();
        capturador.enviarLogEntidade("TESTE_DRIVE","CANCELAMENTO",9L,0.0,7L,"Cliente","CLIENTE","Cancelado");
        assertNotNull(capturador.evento);
        assertEquals("TESTE_DRIVE",capturador.evento.getEntidade());
        assertEquals("CANCELAMENTO",capturador.evento.getTipoOperacao());
    }
}
