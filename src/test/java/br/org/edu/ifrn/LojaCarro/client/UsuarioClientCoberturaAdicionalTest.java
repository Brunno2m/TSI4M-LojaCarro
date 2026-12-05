package br.org.edu.ifrn.LojaCarro.client;

import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.services.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioClientCoberturaAdicionalTest {
    @Test void delegaBuscasEAutenticacao() {
        UsuarioService service=mock(UsuarioService.class);
        UsuarioClient c=new UsuarioClient(service);
        Usuario u=new Usuario();u.setId(7L);u.setNome("Cliente");
        when(service.buscarNomePorId(7L)).thenReturn("Cliente");
        when(service.findById(7L)).thenReturn(Optional.of(u));
        when(service.findAll()).thenReturn(List.of(u));
        when(service.autenticar("email@exemplo.com","senha")).thenReturn(Optional.of(u));
        assertEquals("Usuário desconhecido",c.buscarNomePorId(null));
        assertEquals("Cliente",c.buscarNomePorId(7L));
        assertTrue(c.buscarPorId(7L).isPresent());
        assertEquals(1,c.listarTodos().size());
        assertSame(u,c.autenticar("email@exemplo.com","senha").orElseThrow());
    }
    @Test void metodosLegadosDeEscritaEstaoBloqueados() {
        UsuarioClient c=new UsuarioClient(mock(UsuarioService.class));
        var erro=assertThrows(ResponseStatusException.class,()->c.salvar(new Usuario()));
        assertEquals(403,erro.getStatusCode().value());
        erro=assertThrows(ResponseStatusException.class,()->c.deletar(7L));
        assertEquals(403,erro.getStatusCode().value());
    }
}
