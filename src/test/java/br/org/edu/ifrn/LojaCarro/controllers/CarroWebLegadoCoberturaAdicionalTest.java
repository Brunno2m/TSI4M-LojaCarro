package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.CarroException;
import br.org.edu.ifrn.LojaCarro.client.UsuarioClient;
import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarCarro;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.LogOperacao;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.LogOperacaoRepository;
import br.org.edu.ifrn.LojaCarro.services.CarroService;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Cobertura de manutencao para telas web legadas; nao publica mensagens reais. */
@ExtendWith(MockitoExtension.class)
class CarroWebLegadoCoberturaAdicionalTest {
    @Mock CarroService carros;
    @Mock UsuarioClient usuarioClient;
    @Mock EnviarCarro enviar;
    @Mock LogOperacaoRepository logs;
    CarroWebController controller;

    @BeforeEach void preparar() {
        controller=new CarroWebController();
        ReflectionTestUtils.setField(controller,"carroService",carros);
        ReflectionTestUtils.setField(controller,"usuarioClient",usuarioClient);
        ReflectionTestUtils.setField(controller,"enviar",enviar);
        ReflectionTestUtils.setField(controller,"logOperacaoRepository",logs);
    }
    private Carro carro(String modelo) {
        Carro c=new Carro();c.setId(3L);c.setMarca("Ford");c.setModelo(modelo);
        c.setAno(2024);c.setPreco(70000.0);return c;
    }
    private MockHttpSession sessao(String cargo) {
        MockHttpSession s=new MockHttpSession();
        if(cargo!=null) {
            Usuario u=new Usuario();u.setId(7L);u.setNome("Pessoa");u.setCargo(cargo);u.setLogin("p@exemplo.com");
            s.setAttribute("usuarioLogado",u);
        }
        return s;
    }
    @Test void telaEstoqueExigeLogin() {
        assertEquals("redirect:/login",controller.listarEstoque(sessao(null),null,new ExtendedModelMap()));
    }
    @Test void telaEstoqueFiltraPorModelo() {
        when(carros.findAll()).thenReturn(List.of(carro("Corolla"),carro("Edge")));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("estoque",controller.listarEstoque(sessao("GERENTE")," edge ",model));
        assertEquals(1,((List<?>)model.get("carros")).size());
    }
    @Test void formularioNovoRespeitaPapeis() {
        assertEquals("redirect:/login",controller.novoCarroForm(sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?somenteLeitura=true",controller.novoCarroForm(sessao("PROPRIETARIO"),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?semPermissao=true",controller.novoCarroForm(sessao("CLIENTE"),new ExtendedModelMap()));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("form-carro",controller.novoCarroForm(sessao("GERENTE"),model));
        assertNotNull(model.get("carro"));
    }
    @Test void formularioEdicaoBloqueiaSemPermissao() {
        assertEquals("redirect:/login",controller.editarCarroForm(3L,sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?somenteLeitura=true",controller.editarCarroForm(3L,sessao("PROPRIETARIO"),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?semPermissao=true",controller.editarCarroForm(3L,sessao("CLIENTE"),new ExtendedModelMap()));
    }
    @Test void formularioEdicaoDeVeiculoInexistenteRetornaEstoque() {
        when(carros.findById(3L)).thenReturn(Optional.empty());
        assertEquals("redirect:/estoque",controller.editarCarroForm(3L,sessao("GERENTE"),new ExtendedModelMap()));
    }
    @Test void formularioEdicaoCarregaVeiculo() {
        when(carros.findById(3L)).thenReturn(Optional.of(carro("Edge")));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("form-carro",controller.editarCarroForm(3L,sessao("GERENTE"),model));
        assertNotNull(model.get("carro"));
    }
    @Test void salvarWebRespeitaPermissoes() {
        assertEquals("redirect:/login",controller.salvarCarro(carro("Edge"),sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?somenteLeitura=true",controller.salvarCarro(carro("Edge"),sessao("PROPRIETARIO"),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?semPermissao=true",controller.salvarCarro(carro("Edge"),sessao("CLIENTE"),new ExtendedModelMap()));
        verifyNoInteractions(carros);
    }
    @Test void salvarNovoVeiculoWebDisparaAuditoriaSimulada() {
        Carro c=carro("Edge");c.setId(null);
        Carro salvo=carro("Edge");
        when(carros.save(c)).thenReturn(salvo);
        when(usuarioClient.buscarNomePorId(7L)).thenReturn("Responsavel");
        assertEquals("redirect:/estoque?sucesso=true",controller.salvarCarro(c,sessao("GERENTE"),new ExtendedModelMap()));
        verify(enviar).enviar(any(LogOperacaoDTO.class));
    }
    @Test void editarVeiculoWebUsaUpdate() {
        Carro c=carro("Edge");
        when(carros.update(c)).thenReturn(c);
        when(usuarioClient.buscarNomePorId(7L)).thenReturn("Responsavel");
        assertEquals("redirect:/estoque?sucesso=true",controller.salvarCarro(c,sessao("GERENTE"),new ExtendedModelMap()));
        verify(carros).update(c);
    }
    @Test void erroLegadoExibeFormularioSemSalvar() {
        Carro c=carro("Edge");
        when(carros.update(c)).thenThrow(new CarroException("Erro de estoque"));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("form-carro",controller.salvarCarro(c,sessao("GERENTE"),model));
        assertEquals("Erro de estoque",model.get("erro"));
    }
    @Test void excluirExigePermissao() {
        assertEquals("redirect:/login",controller.deletarCarro(3L,sessao(null)));
        assertEquals("redirect:/estoque?somenteLeitura=true",controller.deletarCarro(3L,sessao("PROPRIETARIO")));
        assertEquals("redirect:/estoque?semPermissao=true",controller.deletarCarro(3L,sessao("CLIENTE")));
    }
    @Test void excluirVeiculoRegistraAuditoria() {
        when(carros.findById(3L)).thenReturn(Optional.of(carro("Edge")));
        when(usuarioClient.buscarNomePorId(7L)).thenReturn("Responsavel");
        assertEquals("redirect:/estoque?deletado=true",controller.deletarCarro(3L,sessao("GERENTE")));
        verify(carros).deleteById(3L);
        verify(enviar).enviar(any(LogOperacaoDTO.class));
    }
    @Test void excluirVeiculoAusenteRegistraId() {
        when(carros.findById(3L)).thenReturn(Optional.empty());
        when(usuarioClient.buscarNomePorId(7L)).thenReturn("Responsavel");
        assertEquals("redirect:/estoque?deletado=true",controller.deletarCarro(3L,sessao("GERENTE")));
        verify(carros).deleteById(3L);
    }
    @Test void consultaLogsNaoPermitePerfisComuns() {
        assertEquals("redirect:/login",controller.exibirLogs(sessao(null),new ExtendedModelMap()));
        assertEquals("redirect:/estoque?semPermissao=true",controller.exibirLogs(sessao("CLIENTE"),new ExtendedModelMap()));
    }
    @Test void consultaLogsPermiteGerencia() {
        when(logs.findAllByOrderByDataHoraDesc()).thenReturn(List.of(new LogOperacao()));
        ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("logs",controller.exibirLogs(sessao("GERENTE"),model));
        assertEquals(1,((List<?>)model.get("logs")).size());
    }
}
