package br.org.edu.ifrn.LojaCarro.config;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminInitializerCoberturaAdicionalTest {
    @Mock UsuarioService usuarios;
    AdminInitializer init;
    @BeforeEach void preparar(){
        init=new AdminInitializer(usuarios);
        ReflectionTestUtils.setField(init,"nome","Admin");
        ReflectionTestUtils.setField(init,"email","admin@exemplo.com");
        ReflectionTestUtils.setField(init,"senha","SenhaTeste123");
    }
    private Usuario usuario(String cargo,boolean ativo) {
        Usuario u=new Usuario();u.setCargo(cargo);u.setAtivo(ativo);return u;
    }
    @Test void evitaRecadastroDoAdministradorExistente() {
        when(usuarios.findByLogin("admin@exemplo.com")).thenReturn(Optional.of(usuario("ADMIN",true)));
        assertDoesNotThrow(()->init.run());
        verify(usuarios,never()).cadastrarAdministrador(anyString(),anyString(),anyString());
    }
    @Test void criaAdministradorQuandoNaoExiste() {
        when(usuarios.findByLogin("admin@exemplo.com")).thenReturn(Optional.empty());
        init.run();
        verify(usuarios).cadastrarAdministrador("Admin","admin@exemplo.com","SenhaTeste123");
    }
    @Test void naoAceitaUsuarioComOutroPerfil() {
        when(usuarios.findByLogin("admin@exemplo.com")).thenReturn(Optional.of(usuario("CLIENTE",true)));
        assertThrows(IllegalStateException.class,()->init.run());
    }
    @Test void naoAceitaAdministradorInativo() {
        when(usuarios.findByLogin("admin@exemplo.com")).thenReturn(Optional.of(usuario("ADMIN",false)));
        assertThrows(IllegalStateException.class,()->init.run());
    }
}
