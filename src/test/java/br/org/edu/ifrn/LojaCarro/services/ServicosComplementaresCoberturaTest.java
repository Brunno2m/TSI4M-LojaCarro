package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.mensageria.Enviar;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarTesteDrive;
import br.org.edu.ifrn.LojaCarro.model.TesteDrive;
import br.org.edu.ifrn.LojaCarro.repository.TesteDriveRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServicosComplementaresCoberturaTest {
    @Mock TesteDriveRepository repo;
    @Mock EnviarTesteDrive enviarTesteDrive;
    TesteDriveService service;

    @BeforeEach void preparar() {
        service=new TesteDriveService();
        ReflectionTestUtils.setField(service,"testeDriveRepository",repo);
        ReflectionTestUtils.setField(service,"enviarTesteDrive",enviarTesteDrive);
    }
    private TesteDrive reserva() {
        TesteDrive t=new TesteDrive();t.setId(20L);t.setClienteNome("Cliente");
        t.setCarroId(3L);t.setCarroModelo("Edge");t.setDataHora(LocalDateTime.of(2027,1,5,10,0));
        t.setVendedorResponsavel("Admin");t.setStatus("CONFIRMADO");return t;
    }
    @Test void listaTodosEFiltraPorStatus() {
        TesteDrive t=reserva();
        when(repo.findAllByOrderByDataHoraDesc()).thenReturn(List.of(t));
        when(repo.findByStatusOrderByDataHoraDesc("CONFIRMADO")).thenReturn(List.of(t));
        assertEquals(1,service.findAll().size());
        assertEquals(1,service.findByStatus("CONFIRMADO").size());
    }
    @Test void consultaIdNuloNaoAcessaRepositorio() {
        assertTrue(service.findById(null).isEmpty());
        verifyNoInteractions(repo);
    }
    @Test void consultaIdValidoDelegaAoRepositorio() {
        when(repo.findById(20L)).thenReturn(Optional.of(reserva()));
        assertTrue(service.findById(20L).isPresent());
    }
    @Test void salvarEmiteAuditoriaComTipoCadastro() {
        TesteDrive t=reserva();
        when(repo.save(t)).thenReturn(t);
        assertSame(t,service.save(t,7L,null,null));
        var captor=ArgumentCaptor.forClass(LogOperacaoDTO.class);
        verify(enviarTesteDrive).enviar(captor.capture());
        assertEquals("CADASTRO",captor.getValue().getTipoOperacao());
        assertEquals("TESTE_DRIVE",captor.getValue().getEntidade());
        assertEquals("VENDEDOR",captor.getValue().getUsuarioCargo());
    }
    @Test void atualizarEmiteAuditoria() {
        TesteDrive t=reserva();t.setStatus("REALIZADO");
        when(repo.save(t)).thenReturn(t);
        assertSame(t,service.update(t,7L,"Admin","ADMIN"));
        var captor=ArgumentCaptor.forClass(LogOperacaoDTO.class);
        verify(enviarTesteDrive).enviar(captor.capture());
        assertEquals("ATUALIZACAO",captor.getValue().getTipoOperacao());
    }
    @Test void exclusaoLegadaRegistraAuditoriaComReservaExistente() {
        when(repo.findById(20L)).thenReturn(Optional.of(reserva()));
        service.deleteById(20L,7L,"Admin","ADMIN");
        verify(repo).deleteById(20L);
        verify(enviarTesteDrive).enviar(any(LogOperacaoDTO.class));
    }
    @Test void exclusaoLegadaLidaComReservaNaoEncontrada() {
        when(repo.findById(20L)).thenReturn(Optional.empty());
        service.deleteById(20L,null,null,null);
        verify(repo).deleteById(20L);
    }
    @Test void produtorDeLogDelegaAClasseEnviar() {
        Enviar enviar=mock(Enviar.class);
        LogProducerService produtor=new LogProducerService();
        ReflectionTestUtils.setField(produtor,"enviar",enviar);
        LogOperacaoDTO dto=new LogOperacaoDTO("USUARIO","LOGIN",1L,0.0,1L,"Nome","CLIENTE","Login");
        produtor.enviarLog(dto);
        verify(enviar).enviar(dto);
    }
}
