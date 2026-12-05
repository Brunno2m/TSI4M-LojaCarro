package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.UsuarioService;
import br.org.edu.ifrn.LojaCarro.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioControllerCoberturaAdicionalTest {
    @Mock UsuarioService usuarios;
    @Mock JwtService tokens;
    UsuarioController controller;
    @BeforeEach void preparar(){controller=new UsuarioController(usuarios,tokens);}
    private Usuario pessoa(String cargo) {
        Usuario u=new Usuario();u.setId(4L);u.setNome("Pessoa");u.setLogin("pessoa@exemplo.com");
        u.setCargo(cargo);u.setAtivo(true);u.setSenha("hash-secreto");return u;
    }
    @Test void cadastroPublicoRetornaClienteSemSenha() {
        var d=new UsuarioController.CadastroRequest("Pessoa","pessoa@exemplo.com","senha123456");
        when(usuarios.cadastrarCliente(d.nome(),d.email(),d.senha())).thenReturn(pessoa("CLIENTE"));
        var r=controller.cadastrar(d);
        assertEquals(HttpStatus.CREATED,r.getStatusCode());
        assertEquals("CLIENTE",r.getBody().perfil());
        assertEquals("pessoa@exemplo.com",r.getBody().email());
    }
    @Test void loginRetornaJwtSemCache() {
        var d=new UsuarioController.LoginRequest("pessoa@exemplo.com","senha123456");
        Usuario u=pessoa("CLIENTE");
        when(usuarios.autenticar(d.email(),d.senha())).thenReturn(Optional.of(u));
        when(tokens.gerarToken(u)).thenReturn("token-exemplo");
        var r=controller.login(d);
        assertEquals(HttpStatus.OK,r.getStatusCode());
        assertEquals("token-exemplo",r.getBody().token());
        assertEquals(3600,r.getBody().expiresIn());
        assertEquals("no-store",r.getHeaders().getCacheControl());
    }
    @Test void falhaNoLoginRetorna401() {
        var d=new UsuarioController.LoginRequest("pessoa@exemplo.com","senha-errada");
        when(usuarios.autenticar(d.email(),d.senha())).thenReturn(Optional.empty());
        var e=assertThrows(ResponseStatusException.class,()->controller.login(d));
        assertEquals(HttpStatus.UNAUTHORIZED,e.getStatusCode());
        verifyNoInteractions(tokens);
    }
    @Test void listaSomenteClientes() {
        when(usuarios.findAll()).thenReturn(List.of(pessoa("CLIENTE"),pessoa("ADMIN")));
        var r=controller.listarClientes();
        assertEquals(1,r.getBody().size());
        assertEquals("CLIENTE",r.getBody().get(0).perfil());
    }
}
