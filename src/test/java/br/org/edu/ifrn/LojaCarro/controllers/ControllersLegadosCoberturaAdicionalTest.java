package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.model.TesteDrive;
import br.org.edu.ifrn.LojaCarro.services.UsuarioService;
import br.org.edu.ifrn.LojaCarro.services.TesteDriveService;
import br.org.edu.ifrn.LojaCarro.client.UsuarioClient;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Testa comportamentos das rotas legadas, sem inicializar servidor ou RabbitMQ. */
class ControllersLegadosCoberturaAdicionalTest {
    private Usuario usuario(String cargo) {
        Usuario u=new Usuario();u.setId(4L);u.setNome("Pessoa");u.setLogin("p@exemplo.com");u.setCargo(cargo);
        return u;
    }
    @Test void loginIndexEDesvioPorPerfil() {
        LoginController c=new LoginController();
        MockHttpSession s=new MockHttpSession();
        assertEquals("redirect:/login",c.index(s));
        s.setAttribute("usuarioLogado",usuario("CLIENTE"));
        assertEquals("redirect:/estoque",c.index(s));
        s.setAttribute("usuarioLogado",usuario("PROPRIETARIO"));
        assertEquals("redirect:/adm",c.index(s));
    }
    @Test void loginPaginaMostraFeedbacksEReaproveitaSessao() {
        LoginController c=new LoginController();
        MockHttpSession s=new MockHttpSession(); ExtendedModelMap model=new ExtendedModelMap();
        assertEquals("login",c.loginPage(s,"1","1",model));
        assertNotNull(model.get("erro"));assertNotNull(model.get("mensagem"));
        s.setAttribute("usuarioLogado",usuario("CLIENTE"));
        assertEquals("redirect:/estoque",c.loginPage(s,null,null,model));
        s.setAttribute("usuarioLogado",usuario("PROPRIETARIO"));
        assertEquals("redirect:/adm",c.loginPage(s,null,null,model));
    }
    @Test void autenticacaoLegadaELogout() {
        LoginController c=new LoginController();UsuarioClient client=mock(UsuarioClient.class);
        ReflectionTestUtils.setField(c,"usuarioClient",client);
        MockHttpSession s=new MockHttpSession();
        when(client.autenticar("p@exemplo.com","senha")).thenReturn(Optional.of(usuario("CLIENTE")));
        assertEquals("redirect:/estoque",c.autenticar("p@exemplo.com","senha",s));
        assertNotNull(s.getAttribute("usuarioLogado"));
        assertEquals("redirect:/login?logout=true",c.logout(s));
    }
    @Test void autenticacaoLegadaRecusaSenhaErrada() {
        LoginController c=new LoginController();UsuarioClient client=mock(UsuarioClient.class);
        ReflectionTestUtils.setField(c,"usuarioClient",client);
        MockHttpSession s=new MockHttpSession();
        when(client.autenticar("p@exemplo.com","errada")).thenReturn(Optional.empty());
        assertEquals("redirect:/login?error=true",c.autenticar("p@exemplo.com","errada",s));
    }
    @Test void autenticacaoLegadaRedirecionaProprietario() {
        LoginController c=new LoginController();UsuarioClient client=mock(UsuarioClient.class);
        ReflectionTestUtils.setField(c,"usuarioClient",client);
        when(client.autenticar("p@exemplo.com","senha")).thenReturn(Optional.of(usuario("PROPRIETARIO")));
        assertEquals("redirect:/adm",c.autenticar("p@exemplo.com","senha",new MockHttpSession()));
    }
    @Test void usuarioRestListaEBuscaComRetorno404() {
        UsuarioRestController c=new UsuarioRestController();UsuarioService s=mock(UsuarioService.class);
        ReflectionTestUtils.setField(c,"usuarioService",s);
        when(s.findAll()).thenReturn(List.of(usuario("CLIENTE")));
        when(s.findById(4L)).thenReturn(Optional.of(usuario("CLIENTE")));
        when(s.findById(5L)).thenReturn(Optional.empty());
        assertEquals(1,c.listar().getBody().size());
        assertEquals(200,c.buscarPorId(4L).getStatusCode().value());
        assertEquals(404,c.buscarPorId(5L).getStatusCode().value());
    }
    @Test void usuarioRestImpedeAlteracoesDoProprietario() {
        UsuarioRestController c=new UsuarioRestController();UsuarioService s=mock(UsuarioService.class);
        ReflectionTestUtils.setField(c,"usuarioService",s);
        Usuario u=usuario("CLIENTE");
        assertEquals(403,c.salvar(u,"PROPRIETARIO","X",1L).getStatusCode().value());
        assertEquals(403,c.atualizar(4L,u,"PROPRIETARIO","X",1L).getStatusCode().value());
        assertEquals(403,c.deletar(4L,"PROPRIETARIO","X",1L).getStatusCode().value());
        verifyNoInteractions(s);
    }
    @Test void usuarioRestDelegaAlteracoes() {
        UsuarioRestController c=new UsuarioRestController();UsuarioService s=mock(UsuarioService.class);
        ReflectionTestUtils.setField(c,"usuarioService",s);
        Usuario u=usuario("CLIENTE");
        when(s.save(u,1L,"Admin","ADMIN")).thenReturn(u);
        when(s.update(u,1L,"Admin","ADMIN")).thenReturn(u);
        assertEquals(200,c.salvar(u,"ADMIN","Admin",1L).getStatusCode().value());
        assertEquals(200,c.atualizar(4L,u,"ADMIN","Admin",1L).getStatusCode().value());
        assertEquals(204,c.deletar(4L,"ADMIN","Admin",1L).getStatusCode().value());
        verify(s).deleteById(4L,1L,"Admin","ADMIN");
    }
    @Test void testDriveRestListaBuscaE404() {
        TesteDriveController c=new TesteDriveController();TesteDriveService s=mock(TesteDriveService.class);
        ReflectionTestUtils.setField(c,"testeDriveService",s);
        TesteDrive t=new TesteDrive();t.setId(1L);
        when(s.findAll()).thenReturn(List.of(t));
        when(s.findById(1L)).thenReturn(Optional.of(t));
        when(s.findById(2L)).thenReturn(Optional.empty());
        assertEquals(1,c.listar().getBody().size());
        assertEquals(200,c.buscarPorId(1L).getStatusCode().value());
        assertEquals(404,c.buscarPorId(2L).getStatusCode().value());
    }
    @Test void testDriveRestImpedeAlteracoesDoProprietario() {
        TesteDriveController c=new TesteDriveController();TesteDriveService s=mock(TesteDriveService.class);
        ReflectionTestUtils.setField(c,"testeDriveService",s);
        TesteDrive t=new TesteDrive();
        assertEquals(403,c.salvar(t,"PROPRIETARIO","X",1L).getStatusCode().value());
        assertEquals(403,c.atualizar(1L,t,"PROPRIETARIO","X",1L).getStatusCode().value());
        assertEquals(403,c.deletar(1L,"PROPRIETARIO","X",1L).getStatusCode().value());
        verifyNoInteractions(s);
    }
    @Test void testDriveRestDelegacaoDosMetodos() {
        TesteDriveController c=new TesteDriveController();TesteDriveService s=mock(TesteDriveService.class);
        ReflectionTestUtils.setField(c,"testeDriveService",s);
        TesteDrive t=new TesteDrive();
        when(s.save(t,1L,"Admin","ADMIN")).thenReturn(t);
        when(s.update(t,1L,"Admin","ADMIN")).thenReturn(t);
        assertEquals(200,c.salvar(t,"ADMIN","Admin",1L).getStatusCode().value());
        assertEquals(200,c.atualizar(2L,t,"ADMIN","Admin",1L).getStatusCode().value());
        assertEquals(2L,t.getId());
        assertEquals(204,c.deletar(2L,"ADMIN","Admin",1L).getStatusCode().value());
        verify(s).deleteById(2L,1L,"Admin","ADMIN");
    }
}
