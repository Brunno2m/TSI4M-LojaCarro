package br.org.edu.ifrn.LojaCarro.model;

import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoCriacaoRequest;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoResponse;
import br.org.edu.ifrn.LojaCarro.dto.DisponibilidadeResponse;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class EntidadesEEventosCoberturaAdicionalTest {
    @Test void entidadeTesteDriveCalculaTerminoEMapeiaRelacionamentos() {
        Usuario u=new Usuario();u.setId(7L);u.setNome("Cliente");
        Carro c=new Carro();c.setId(3L);c.setMarca("Ford");c.setModelo("Edge");
        TesteDrive t=new TesteDrive();t.setId(11L);t.setUsuario(u);t.setCarro(c);
        LocalDateTime inicio=LocalDateTime.of(2027,1,5,10,0);
        t.setDataHora(inicio);
        assertEquals(inicio.plusMinutes(30),t.getFim());
        assertEquals(7L,t.getUsuarioId());
        assertEquals(3L,t.getCarroId());
        assertEquals("Cliente",t.getClienteNome());
        assertEquals("Edge",t.getCarroModelo());
        t.setStatus("CANCELADO");t.setCanceladoEm(inicio.minusDays(1));
        assertEquals("CANCELADO",t.getStatus());
        assertNotNull(t.getCanceladoEm());
    }
    @Test void testeDriveLegadoMantemDadosDeExibicao() {
        LocalDateTime data=LocalDateTime.of(2027,1,5,9,0);
        TesteDrive t=new TesteDrive("Cliente","999","cpf","cnh",3L,"Edge",data,"Vendedor","Obs");
        assertEquals("Cliente",t.getClienteNome());
        assertEquals("999",t.getClienteTelefone());
        assertEquals("cpf",t.getClienteCpf());
        assertEquals("cnh",t.getClienteCnh());
        assertEquals("Vendedor",t.getVendedorResponsavel());
        assertEquals("Obs",t.getObservacoes());
        assertEquals(data.plusMinutes(30),t.getFim());
        t.setDataHora(null);
        assertNull(t.getFim());
    }
    @Test void logOperacaoAdotaValoresPadraoEReferencias() {
        LogOperacao log=new LogOperacao();
        log.setTipoOperacao("CADASTRO");log.setEntidade(null);
        log.setCarroId(5L);log.setCarroModelo("Corolla");log.setCarroAno(2024);
        log.setCarroPreco(95000.0);log.setDetalhes(null);
        log.prepararPersistencia();
        assertEquals("CARRO",log.getEntidade());
        assertEquals(5L,log.getReferenciaId());
        assertEquals(95000.0,log.getValor());
        assertEquals("Operação: CADASTRO",log.getDetalhes());
        assertNotNull(log.getDataHora());
    }
    @Test void logOperacaoValoresExplicitosPrevalecem() {
        LocalDateTime data=LocalDateTime.of(2027,1,5,9,0);
        LogOperacao log=new LogOperacao("USUARIO","ATUALIZACAO",13L,7L,"Admin","ADMIN",0.0,"Alterou perfil");
        log.setId(17L);log.setDataHora(data);
        log.setReferenciaId(13L);log.setPercentualComissao(5.0);log.setValorComissao(100.0);
        log.prepararPersistencia();
        assertEquals(17L,log.getId());assertEquals(13L,log.getReferenciaId());
        assertEquals("USUARIO",log.getEntidade());
        assertEquals("ATUALIZACAO",log.getTipoOperacao());
        assertEquals(7L,log.getUsuarioId());
        assertEquals("Admin",log.getUsuarioNome());
        assertEquals("ADMIN",log.getUsuarioCargo());
        assertEquals(5.0,log.getPercentualComissao());
        assertEquals(100.0,log.getValorComissao());
        assertEquals(data,log.getDataHora());
    }
    @Test void dtoAuditoriaPreencheInformacoesEValorDeFallback() {
        LogOperacaoDTO dto=new LogOperacaoDTO();
        dto.setTipoOperacao("CADASTRO");dto.setCarroId(12L);dto.setCarroModelo("Edge");
        dto.setCarroAno(2024);dto.setCarroPreco(120000.0);
        dto.setUsuarioId(7L);dto.setUsuarioNome("Cliente");dto.setUsuarioCargo("CLIENTE");
        dto.setDetalhes("Teste");dto.setPercentualComissao(3.0);dto.setValorComissao(10.0);
        assertEquals("CARRO",dto.getEntidade());
        assertEquals(12L,dto.getReferenciaId());
        assertEquals(120000.0,dto.getValor());
        assertEquals("Edge",dto.getCarroModelo());
        assertEquals(2024,dto.getCarroAno());
        assertEquals(7L,dto.getUsuarioId());
        assertEquals("Cliente",dto.getUsuarioNome());
        assertEquals("CLIENTE",dto.getUsuarioCargo());
        assertEquals(3.0,dto.getPercentualComissao());
        assertEquals(10.0,dto.getValorComissao());
        assertTrue(dto.toString().contains("CADASTRO"));
    }
    @Test void dtoGenericoMantemEntidadeEReferencia() {
        LogOperacaoDTO dto=new LogOperacaoDTO("TESTE_DRIVE","CANCELAMENTO",15L,0.0,7L,"Teste","CLIENTE","Cancelou");
        dto.setEntidade("TESTE_DRIVE");dto.setReferenciaId(15L);dto.setValor(0.0);
        dto.setDataHora(LocalDateTime.of(2027,1,5,10,0));
        assertEquals("TESTE_DRIVE",dto.getEntidade());
        assertEquals(15L,dto.getReferenciaId());
        assertEquals(0.0,dto.getValor());
        assertEquals("Cancelou",dto.getDetalhes());
    }
    @Test void recordsDeAgendamentoSaoImutaveis() {
        var data=LocalDateTime.of(2027,1,5,10,0);
        var pedido=new AgendamentoCriacaoRequest(3L,data);
        var livre=new DisponibilidadeResponse(3L,data,data.plusMinutes(30),true,"LIVRE");
        var resposta=new AgendamentoResponse(1L,7L,"Cliente",3L,"Ford","Edge",data,data.plusMinutes(30),"CONFIRMADO",null);
        assertEquals(3L,pedido.carroId());
        assertTrue(livre.disponivel());
        assertEquals("CONFIRMADO",resposta.status());
        assertNull(resposta.canceladoEm());
    }
}
