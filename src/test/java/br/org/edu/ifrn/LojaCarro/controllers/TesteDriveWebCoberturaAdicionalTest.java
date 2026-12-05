package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.TesteDrive;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.CarroService;
import br.org.edu.ifrn.LojaCarro.services.TesteDriveService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.ui.ExtendedModelMap;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TesteDriveWebCoberturaAdicionalTest {
    @Mock TesteDriveService testes;
    @Mock CarroService carros;
    TesteDriveWebController controller;
    @BeforeEach void preparar(){
        controller=new TesteDriveWebController();
        ReflectionTestUtils.setField(controller,"testeDriveService",testes);
        ReflectionTestUtils.setField(controller,"carroService",carros);
    }
    private MockHttpSession sessao(String cargo){
        MockHttpSession s=new MockHttpSession();
        if(cargo!=null){Usuario u=new Usuario();u.setId(7L);u.setNome("Cliente");u.setCargo(cargo);s.setAttribute("usuarioLogado",u);}
        return s;
    }
    private TesteDrive reserva(){TesteDrive t=new TesteDrive();t.setId(9L);return t;}
    @Test void listarExigeLogin() {
        assertEquals("redirect:/login",controller.listar(sessao(null),null,new ExtendedModelMap()));
    }
    @Test void listarTodosEFiltrarPorStatus() {
        when(testes.findAll()).thenReturn(List.of(reserva()));
        assertEquals("teste-drive",controller.listar(sessao("CLIENTE"),"TODOS",new ExtendedModelMap()));
        when(testes.findByStatus("CONFIRMADO")).thenReturn(List.of(reserva()));
        assertEquals("teste-drive",controller.listar(sessao("CLIENTE"),"confirmado",new ExtendedModelMap()));
    }
    @Test void formularioNovoExigeLoginERespeitaLeitura() {
        assertEquals("redirect:/login",controller.novoForm(sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/teste-drive?somenteLeitura=true",controller.novoForm(sessao("PROPRIETARIO"),new ExtendedModelMap()));
        when(carros.findAll()).thenReturn(List.of(new Carro()));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("form-teste-drive",controller.novoForm(sessao("GERENTE"),model));
        assertNotNull(model.get("testeDrive"));
    }
    @Test void formularioEditarComReservaAusenteRetornaLista() {
        assertEquals("redirect:/login",controller.editarForm(9L,sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/teste-drive?somenteLeitura=true",controller.editarForm(9L,sessao("PROPRIETARIO"),new ExtendedModelMap()));
        when(testes.findById(9L)).thenReturn(Optional.empty());
        assertEquals("redirect:/teste-drive",controller.editarForm(9L,sessao("GERENTE"),new ExtendedModelMap()));
    }
    @Test void formularioEditarCarregaReservaECarros() {
        when(testes.findById(9L)).thenReturn(Optional.of(reserva()));
        when(carros.findAll()).thenReturn(List.of(new Carro()));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("form-teste-drive",controller.editarForm(9L,sessao("GERENTE"),model));
        assertNotNull(model.get("testeDrive"));
        assertEquals(1,((List<?>)model.get("carros")).size());
    }
    @Test void salvarRespeitaPermissoes() {
        assertEquals("redirect:/login",controller.salvar(reserva(),sessao(null)));
        assertEquals("redirect:/teste-drive?somenteLeitura=true",controller.salvar(reserva(),sessao("PROPRIETARIO")));
        verifyNoInteractions(testes);
    }
    @Test void salvarNovoAgendamentoAtualizaModeloDoCarro() {
        TesteDrive t=reserva();t.setId(null);t.setCarroId(3L);
        Carro c=new Carro();c.setModelo("Edge");c.setAno(2024);
        when(carros.findById(3L)).thenReturn(Optional.of(c));
        assertEquals("redirect:/teste-drive?sucesso=true",controller.salvar(t,sessao("GERENTE")));
        assertEquals("Edge (2024)",t.getCarroModelo());
        assertEquals("Cliente",t.getVendedorResponsavel());
        verify(testes).save(t,7L,"Cliente","GERENTE");
    }
    @Test void salvarEdicaoUsaUpdate() {
        TesteDrive t=reserva();
        assertEquals("redirect:/teste-drive?sucesso=true",controller.salvar(t,sessao("GERENTE")));
        verify(testes).update(t,7L,"Cliente","GERENTE");
    }
    @Test void excluirVerificaSessaoEExecutaServico() {
        assertEquals("redirect:/login",controller.deletar(9L,sessao(null)));
        assertEquals("redirect:/teste-drive?somenteLeitura=true",controller.deletar(9L,sessao("PROPRIETARIO")));
        assertEquals("redirect:/teste-drive?deletado=true",controller.deletar(9L,sessao("GERENTE")));
        verify(testes).deleteById(9L,7L,"Cliente","GERENTE");
    }
}
