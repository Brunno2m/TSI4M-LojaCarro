package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.ClienteAdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClienteAdminControllerCoberturaAdicionalTest {
    @Mock ClienteAdminService service;
    ClienteAdminController controller;
    @BeforeEach void preparar() { controller=new ClienteAdminController(service); }
    private Jwt jwt(String perfil,String id,String nome) {
        return Jwt.withTokenValue("teste").header("alg","HS256").subject(id)
                .claim("perfil",perfil).claim("nome",nome).build();
    }
    private void status(int esperado,Runnable executar) {
        var ex=assertThrows(ResponseStatusException.class,executar::run);
        assertEquals(esperado,ex.getStatusCode().value());
    }
    @Test void adminCriaClienteSemAceitarPerfilArbitrario() {
        Usuario u=new Usuario(); u.setId(10L);u.setNome("Fulano");u.setLogin("teste@exemplo.com");u.setCargo("CLIENTE");u.setAtivo(true);
        var dados=new ClienteAdminController.CadastroClienteRequest("Fulano","teste@exemplo.com","SenhaTeste123");
        when(service.criarCliente("Fulano","teste@exemplo.com","SenhaTeste123",9L,"Admin"))
                .thenReturn(u);
        var resposta=controller.criar(dados,jwt("ADMIN","9","Admin"));
        assertEquals(HttpStatus.CREATED,resposta.getStatusCode());
        assertEquals("CLIENTE",resposta.getBody().perfil());
    }
    @Test void adminDesativaClientePorId() {
        var resultado=controller.desativar(11L,jwt("ADMIN","9","Admin"));
        assertEquals(HttpStatus.NO_CONTENT,resultado.getStatusCode());
        verify(service).desativarCliente(11L,9L,"Admin");
    }
    @Test void nomeVazioUsaFallback() {
        controller.desativar(11L,jwt("ADMIN","9","  "));
        verify(service).desativarCliente(11L,9L,"Administrador");
    }
    @Test void somenteAdminPodeCriarOuExcluir() {
        var dados=new ClienteAdminController.CadastroClienteRequest("A","a@exemplo.com","SenhaTeste123");
        status(403,()->controller.criar(dados,jwt("CLIENTE","9","Cliente")));
        status(403,()->controller.desativar(11L,null));
        verifyNoInteractions(service);
    }
    @Test void tokenInvalidoRetorna401() {
        status(401,()->controller.desativar(11L,jwt("ADMIN","texto","Admin")));
        status(401,()->controller.desativar(11L,jwt("ADMIN","0","Admin")));
        verifyNoInteractions(service);
    }
}
