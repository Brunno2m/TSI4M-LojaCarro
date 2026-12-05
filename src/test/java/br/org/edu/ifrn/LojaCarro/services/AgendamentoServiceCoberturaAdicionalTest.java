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
class AgendamentoServiceCoberturaAdicionalTest {
    @Mock CarroRepository carros;
    @Mock UsuarioRepository usuarios;
    @Mock TesteDriveRepository reservas;
    @Mock EnviarTesteDrive auditoria;
    AgendamentoService service;
    LocalDateTime inicio;

    @BeforeEach void preparar() {
        service = new AgendamentoService(carros,usuarios,reservas,auditoria,"08:00","18:00",true,false);
        inicio = LocalDateTime.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY))
                .withHour(10).withMinute(0).withSecond(0).withNano(0);
    }
    private Usuario usuario(String cargo,boolean ativo) {
        Usuario u=new Usuario(); u.setId(7L); u.setNome("Cliente"); u.setCargo(cargo); u.setAtivo(ativo); return u;
    }
    private Carro carro(String situacao) {
        Carro c=new Carro(); c.setId(3L); c.setMarca("Toyota"); c.setModelo("Corolla");c.setSituacao(situacao); return c;
    }
    private TesteDrive reserva(String status,LocalDateTime data) {
        TesteDrive t=new TesteDrive(); t.setId(19L); t.setUsuario(usuario("CLIENTE",true));
        t.setCarro(carro("DISPONIVEL"));t.setDataHora(data);t.setStatus(status); return t;
    }
    private void status(int esperado,Runnable tarefa) {
        var ex=assertThrows(ResponseStatusException.class,tarefa::run);
        assertEquals(esperado,ex.getStatusCode().value());
    }
    private void usuarioAtivo() {
        when(usuarios.findById(7L)).thenReturn(Optional.of(usuario("CLIENTE",true)));
    }
    private void carroDisponivel() {
        when(carros.buscarParaAgendamento(3L)).thenReturn(Optional.of(carro("DISPONIVEL")));
    }
    private void reservaBloqueada(TesteDrive t) {
        when(reservas.findById(19L)).thenReturn(Optional.of(t));
        carroDisponivel();
        when(reservas.buscarParaAtualizacao(19L)).thenReturn(Optional.of(t));
    }
    @Test void construtorRejeitaHorarioDeFuncionamentoInvalido() {
        assertThrows(IllegalArgumentException.class,()->new AgendamentoService(
                carros,usuarios,reservas,auditoria,"18:00","08:00",true,false));
    }
    @Test void dataNulaNaoPodeSerConsultada() {
        status(400,()->service.consultarDisponibilidade(3L,null));
    }
    @Test void idDeVeiculoNaoPodeSerZero() {
        status(400,()->service.consultarDisponibilidade(0L,inicio));
        status(400,()->service.consultarDisponibilidade(null,inicio));
    }
    @Test void domingoDesabilitadoRetornaMotivoEspecifico() {
        LocalDateTime domingo=inicio.with(TemporalAdjusters.next(DayOfWeek.SUNDAY));
        assertEquals("LOJA_FECHADA_NESTE_DIA",service.consultarDisponibilidade(3L,domingo).motivo());
        verifyNoInteractions(carros);
    }
    @Test void sabadoDesabilitadoRetornaMotivoEspecifico() {
        service=new AgendamentoService(carros,usuarios,reservas,auditoria,"08:00","18:00",false,false);
        LocalDateTime sabado=inicio.with(TemporalAdjusters.next(DayOfWeek.SATURDAY));
        assertEquals("LOJA_FECHADA_NESTE_DIA",service.consultarDisponibilidade(3L,sabado).motivo());
    }
    @Test void horarioAntesDaAberturaEhRejeitado() {
        assertEquals("FORA_DO_HORARIO_DE_FUNCIONAMENTO",
                service.consultarDisponibilidade(3L,inicio.withHour(7)).motivo());
    }
    @Test void horarioAposFechamentoEhRejeitado() {
        assertEquals("FORA_DO_HORARIO_DE_FUNCIONAMENTO",
                service.consultarDisponibilidade(3L,inicio.withHour(17).withMinute(45)).motivo());
    }
    @Test void horarioPassadoRetornaMotivo() {
        assertEquals("DATA_PASSADA",
                service.consultarDisponibilidade(3L,LocalDateTime.now().minusHours(2)).motivo());
    }
    @Test void disponibilidadeDeVeiculoNaoEncontradoRetorna404() {
        when(carros.findById(3L)).thenReturn(Optional.empty());
        status(404,()->service.consultarDisponibilidade(3L,inicio));
    }
    @Test void disponibilidadeDeCarroInativoEhFalsa() {
        when(carros.findById(3L)).thenReturn(Optional.of(carro("INATIVO")));
        assertEquals("VEICULO_INDISPONIVEL",service.consultarDisponibilidade(3L,inicio).motivo());
    }
    @Test void agendarSemObjetoEhRejeitado() {
        status(400,()->service.agendar(7L,null));
    }
    @Test void agendarComIdNegativoEhRejeitado() {
        status(400,()->service.agendar(7L,new AgendamentoCriacaoRequest(-1L,inicio)));
    }
    @Test void agendarComInicioNuloEhRejeitado() {
        status(400,()->service.agendar(7L,new AgendamentoCriacaoRequest(3L,null)));
    }
    @Test void agendarComClienteNaoEncontradoRetorna401() {
        when(usuarios.findById(7L)).thenReturn(Optional.empty());
        status(401,()->service.agendar(7L,new AgendamentoCriacaoRequest(3L,inicio)));
    }
    @Test void administradorNaoPodeFazerReservaComoCliente() {
        when(usuarios.findById(7L)).thenReturn(Optional.of(usuario("ADMIN",true)));
        status(403,()->service.agendar(7L,new AgendamentoCriacaoRequest(3L,inicio)));
    }
    @Test void agendarVeiculoInexistenteRetorna404() {
        usuarioAtivo();
        when(carros.buscarParaAgendamento(3L)).thenReturn(Optional.empty());
        status(404,()->service.agendar(7L,new AgendamentoCriacaoRequest(3L,inicio)));
    }
    @Test void listarMeusFiltraPeloUsuario() {
        when(reservas.findByUsuario_IdOrderByDataHoraDesc(7L))
                .thenReturn(List.of(reserva("CONFIRMADO",inicio)));
        assertEquals(1,service.listarMeus(7L).size());
    }
    @Test void listarMeusRejeitaIdNulo() {
        status(400,()->service.listarMeus(null));
    }
    @Test void buscarReservaComoProprietario() {
        TesteDrive r=reserva("CONFIRMADO",inicio);
        when(reservas.findById(19L)).thenReturn(Optional.of(r));
        assertEquals(19L,service.buscar(19L,7L,false).id());
    }
    @Test void adminPodeBuscarReservaDeOutro() {
        TesteDrive r=reserva("CONFIRMADO",inicio);
        when(reservas.findById(19L)).thenReturn(Optional.of(r));
        assertEquals(19L,service.buscar(19L,99L,true).id());
    }
    @Test void clienteNaoPodeConsultarReservaDeOutro() {
        when(reservas.findById(19L)).thenReturn(Optional.of(reserva("CONFIRMADO",inicio)));
        status(404,()->service.buscar(19L,99L,false));
    }
    @Test void buscarReservaInexistenteRetorna404() {
        when(reservas.findById(19L)).thenReturn(Optional.empty());
        status(404,()->service.buscar(19L,7L,false));
    }
    @Test void filtrosAdminRejeitamCarroInvalido() {
        status(400,()->service.listarAdministrativo(null,-2L));
    }
    @Test void cancelarReservaJaCanceladaRetorna409() {
        reservaBloqueada(reserva("CANCELADO",inicio));
        status(409,()->service.cancelar(19L,7L,"Cliente",false));
        verify(reservas,never()).save(any(TesteDrive.class));
    }
    @Test void cancelamentoAdminPodeCancelarReservaAlheia() {
        TesteDrive r=reserva("CONFIRMADO",inicio);
        reservaBloqueada(r);
        when(reservas.save(r)).thenReturn(r);
        assertEquals("CANCELADO",service.cancelar(19L,99L,"Admin",true).status());
        assertNotNull(r.getCanceladoEm());
        verify(auditoria).enviar(any(LogOperacaoDTO.class));
    }
    @Test void iniciarAntesDoHorarioRetorna409() {
        reservaBloqueada(reserva("CONFIRMADO",inicio));
        status(409,()->service.iniciar(19L,9L,"Admin"));
    }
    @Test void iniciarReservaCanceladaEhProibido() {
        reservaBloqueada(reserva("CANCELADO",inicio));
        status(409,()->service.iniciar(19L,9L,"Admin"));
    }
    @Test void iniciarConflitaComOutroTesteEmAndamento() {
        TesteDrive r=reserva("CONFIRMADO",LocalDateTime.now().minusHours(1));
        reservaBloqueada(r);
        when(reservas.existeTesteEmAndamento(3L)).thenReturn(true);
        status(409,()->service.iniciar(19L,9L,"Admin"));
    }
    @Test void iniciarReservaValidaMudaStatus() {
        TesteDrive r=reserva("CONFIRMADO",LocalDateTime.now().minusHours(1));
        reservaBloqueada(r);
        when(reservas.save(r)).thenReturn(r);
        assertEquals("EM_ANDAMENTO",service.iniciar(19L,9L,"Admin").status());
        verify(auditoria).enviar(any(LogOperacaoDTO.class));
    }
    @Test void concluirReservaSemInicioRetorna409() {
        reservaBloqueada(reserva("CONFIRMADO",inicio));
        status(409,()->service.concluir(19L,9L,"Admin"));
    }
    @Test void concluirTesteEmAndamentoMudaParaRealizado() {
        TesteDrive r=reserva("EM_ANDAMENTO",LocalDateTime.now().minusHours(1));
        reservaBloqueada(r);
        when(reservas.save(r)).thenReturn(r);
        assertEquals("REALIZADO",service.concluir(19L,9L,"Admin").status());
        verify(auditoria).enviar(any(LogOperacaoDTO.class));
    }
}
