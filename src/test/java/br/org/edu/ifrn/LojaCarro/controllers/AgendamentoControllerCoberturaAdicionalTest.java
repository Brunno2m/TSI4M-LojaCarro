package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.dto.AgendamentoCriacaoRequest;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoResponse;
import br.org.edu.ifrn.LojaCarro.dto.DisponibilidadeResponse;
import br.org.edu.ifrn.LojaCarro.services.AgendamentoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgendamentoControllerCoberturaAdicionalTest {
    @Mock AgendamentoService servico;
    AgendamentoController controller;
    LocalDateTime inicio;
    Jwt cliente,admin;

    @BeforeEach void preparar() {
        controller = new AgendamentoController(servico);
        inicio = LocalDateTime.now().plusDays(5).withHour(10).withMinute(0).withSecond(0).withNano(0);
        cliente = token("CLIENTE","7");
        admin = token("ADMIN","9");
    }
    private Jwt token(String perfil,String subject) {
        return Jwt.withTokenValue("token-ficticio").header("alg","HS256")
                .subject(subject).claim("perfil",perfil).claim("nome","Teste").build();
    }
    private AgendamentoResponse resposta(String status) {
        return new AgendamentoResponse(11L,7L,"Cliente",3L,"Toyota","Corolla",
                inicio,inicio.plusMinutes(30),status,null);
    }
    private void status(int esperado,Runnable executar) {
        ResponseStatusException ex=assertThrows(ResponseStatusException.class, executar::run);
        assertEquals(esperado,ex.getStatusCode().value());
    }
    @Test void disponibilidadePublicaDelegaAoServico() {
        var d=new DisponibilidadeResponse(3L,inicio,inicio.plusMinutes(30),true,"LIVRE");
        when(servico.consultarDisponibilidade(3L,inicio)).thenReturn(d);
        assertSame(d,controller.disponibilidade(3L,inicio));
    }
    @Test void criacaoRetornaHttp201EUriDoNovoAgendamento() {
        var dados=new AgendamentoCriacaoRequest(3L,inicio);
        when(servico.agendar(7L,dados)).thenReturn(resposta("CONFIRMADO"));
        var r=controller.agendar(dados,cliente);
        assertEquals(HttpStatus.CREATED,r.getStatusCode());
        assertEquals("/api/agendamentos/11",r.getHeaders().getLocation().toString());
        assertEquals("CONFIRMADO",r.getBody().status());
    }
    @Test void agendarSemJwtRetorna401() {
        status(401,()->controller.agendar(new AgendamentoCriacaoRequest(3L,inicio),null));
        verifyNoInteractions(servico);
    }
    @Test void agendarComSubjectInvalidoRetorna401() {
        status(401,()->controller.agendar(new AgendamentoCriacaoRequest(3L,inicio),token("CLIENTE","nao-numero")));
        status(401,()->controller.agendar(new AgendamentoCriacaoRequest(3L,inicio),token("CLIENTE","-1")));
        verifyNoInteractions(servico);
    }
    @Test void listaSomenteAsReservasDoUsuarioIdentificadoNoJwt() {
        when(servico.listarMeus(7L)).thenReturn(List.of(resposta("CONFIRMADO")));
        assertEquals(1,controller.meus(cliente).size());
        verify(servico).listarMeus(7L);
    }
    @Test void adminListaComFiltros() {
        LocalDate data=inicio.toLocalDate();
        when(servico.listarAdministrativo(data,3L)).thenReturn(List.of(resposta("CONFIRMADO")));
        assertEquals(1,controller.listarAdmin(data,3L).size());
    }
    @Test void buscarReservaConsideraPerfil() {
        when(servico.buscar(11L,7L,false)).thenReturn(resposta("CONFIRMADO"));
        when(servico.buscar(11L,9L,true)).thenReturn(resposta("CONFIRMADO"));
        assertEquals(11L,controller.buscar(11L,cliente).id());
        assertEquals(11L,controller.buscar(11L,admin).id());
    }
    @Test void cancelarPassaIdDeQuemSolicitou() {
        when(servico.cancelar(11L,7L,"Teste",false)).thenReturn(resposta("CANCELADO"));
        assertEquals("CANCELADO",controller.cancelar(11L,cliente).status());
    }
    @Test void adminPodeCancelar() {
        when(servico.cancelar(11L,9L,"Teste",true)).thenReturn(resposta("CANCELADO"));
        assertEquals("CANCELADO",controller.cancelar(11L,admin).status());
    }
    @Test void adminPodeIniciarEConcluir() {
        when(servico.iniciar(11L,9L,"Teste")).thenReturn(resposta("EM_ANDAMENTO"));
        when(servico.concluir(11L,9L,"Teste")).thenReturn(resposta("REALIZADO"));
        assertEquals("EM_ANDAMENTO",controller.iniciar(11L,admin).status());
        assertEquals("REALIZADO",controller.concluir(11L,admin).status());
    }
}
