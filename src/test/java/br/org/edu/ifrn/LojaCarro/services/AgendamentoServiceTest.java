package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.AgendamentoCriacaoRequest;
import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarTesteDrive;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.TesteDrive;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.TesteDriveRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgendamentoServiceTest {
    @Mock private CarroRepository carroRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private TesteDriveRepository agendamentoRepository;
    @Mock private EnviarTesteDrive enviarTesteDrive;
    private AgendamentoService service;

    @BeforeEach
    void configurar() {
        service = new AgendamentoService(carroRepository, usuarioRepository,
                agendamentoRepository, enviarTesteDrive, "08:00", "18:00", true, false);
    }

    private LocalDateTime futuro() {
        return LocalDateTime.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY))
                .withHour(10).withMinute(0).withSecond(0).withNano(0);
    }

    private Usuario cliente(boolean ativo) {
        Usuario u = new Usuario();
        u.setId(7L); u.setNome("Cliente de teste"); u.setLogin("cliente@exemplo.com");
        u.setCargo("CLIENTE"); u.setAtivo(ativo);
        return u;
    }

    private Carro carro(String situacao) {
        Carro c = new Carro();
        c.setId(3L); c.setMarca("Toyota"); c.setModelo("Corolla"); c.setSituacao(situacao);
        return c;
    }

    private TesteDrive reserva(String status, LocalDateTime inicio) {
        TesteDrive a = new TesteDrive();
        a.setId(99L); a.setUsuario(cliente(true)); a.setCarro(carro("DISPONIVEL"));
        a.setDataHora(inicio); a.setStatus(status);
        return a;
    }

    @Test
    void agendaComDuracao30MinutosEAuditoria() {
        LocalDateTime inicio = futuro();
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(cliente(true)));
        when(carroRepository.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        when(agendamentoRepository.save(any(TesteDrive.class))).thenAnswer(i -> {
            TesteDrive a = i.getArgument(0); a.setId(99L); return a;
        });
        var r = service.agendar(7L, new AgendamentoCriacaoRequest(3L, inicio));
        assertEquals(99L, r.id());
        assertEquals("CONFIRMADO", r.status());
        assertEquals(inicio.plusMinutes(30), r.fim());
        verify(carroRepository).buscarParaAgendamento(3L);
        verify(agendamentoRepository).existeConflito(eq(3L), eq(inicio),
                eq(inicio.plusMinutes(30)), anyCollection());
        verify(enviarTesteDrive).enviar(any(LogOperacaoDTO.class));
    }

    @Test
    void impedeHorarioConflitante() {
        LocalDateTime inicio = futuro();
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(cliente(true)));
        when(carroRepository.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        when(agendamentoRepository.existeConflito(eq(3L), eq(inicio),
                eq(inicio.plusMinutes(30)), anyCollection())).thenReturn(true);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.agendar(7L, new AgendamentoCriacaoRequest(3L, inicio)));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(agendamentoRepository, never()).save(any(TesteDrive.class));
    }

    @Test
    void impedeVeiculoVendido() {
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(cliente(true)));
        when(carroRepository.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("VENDIDO")));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.agendar(7L, new AgendamentoCriacaoRequest(3L, futuro())));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(agendamentoRepository, never()).save(any(TesteDrive.class));
    }

    @Test
    void impedeClienteInativo() {
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(cliente(false)));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.agendar(7L, new AgendamentoCriacaoRequest(3L, futuro())));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(carroRepository);
    }

    @Test
    void impedeDataPassada() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.agendar(7L, new AgendamentoCriacaoRequest(3L,
                        LocalDateTime.now().minusDays(1))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verifyNoInteractions(usuarioRepository);
    }

    @Test
    void impedeAgendamentoForaDoHorario() {
        LocalDateTime inicio = futuro().withHour(17).withMinute(45);
        var r = service.consultarDisponibilidade(3L, inicio);
        assertFalse(r.disponivel());
        assertEquals("FORA_DO_HORARIO_DE_FUNCIONAMENTO", r.motivo());
    }

    @Test
    void informaHorarioLivre() {
        LocalDateTime inicio = futuro();
        when(carroRepository.findById(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        var r = service.consultarDisponibilidade(3L, inicio);
        assertTrue(r.disponivel());
        assertEquals("LIVRE", r.motivo());
    }

    @Test
    void informaHorarioOcupado() {
        LocalDateTime inicio = futuro();
        when(carroRepository.findById(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        when(agendamentoRepository.existeConflito(eq(3L), eq(inicio),
                eq(inicio.plusMinutes(30)), anyCollection())).thenReturn(true);
        assertEquals("HORARIO_OCUPADO",
                service.consultarDisponibilidade(3L, inicio).motivo());
    }

    @Test
    void cancelaReservaFuturaSemApagarRegistro() {
        TesteDrive a = reserva("CONFIRMADO", futuro());
        when(agendamentoRepository.findById(99L)).thenReturn(Optional.of(a));
        when(carroRepository.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        when(agendamentoRepository.buscarParaAtualizacao(99L)).thenReturn(Optional.of(a));
        when(agendamentoRepository.save(a)).thenReturn(a);
        var r = service.cancelar(99L, 7L, "Cliente de teste", false);
        assertEquals("CANCELADO", r.status());
        assertNotNull(r.canceladoEm());
        verify(agendamentoRepository, never()).delete(any(TesteDrive.class));
        verify(enviarTesteDrive).enviar(any(LogOperacaoDTO.class));
    }

    @Test
    void clienteNaoConsegueCancelarReservaDeOutro() {
        TesteDrive a = reserva("CONFIRMADO", futuro());
        when(agendamentoRepository.findById(99L)).thenReturn(Optional.of(a));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.cancelar(99L, 8L, "Outro", false));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verifyNoInteractions(carroRepository);
    }

    @Test
    void naoCancelaReservaPassada() {
        TesteDrive a = reserva("CONFIRMADO", LocalDateTime.now().minusDays(1));
        when(agendamentoRepository.findById(99L)).thenReturn(Optional.of(a));
        when(carroRepository.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
        when(agendamentoRepository.buscarParaAtualizacao(99L)).thenReturn(Optional.of(a));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.cancelar(99L, 7L, "Cliente", false));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void filtraAgendamentosAdministrativosPorDiaECarro() {
        TesteDrive a = reserva("CONFIRMADO", futuro());
        when(agendamentoRepository.findAllByOrderByDataHoraDesc()).thenReturn(List.of(a));
        assertEquals(1, service.listarAdministrativo(a.getDataHora().toLocalDate(), 3L).size());
        assertTrue(service.listarAdministrativo(a.getDataHora().toLocalDate().plusDays(1), 3L).isEmpty());
    }
}
