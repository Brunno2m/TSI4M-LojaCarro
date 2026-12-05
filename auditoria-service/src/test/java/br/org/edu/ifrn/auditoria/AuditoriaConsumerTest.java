package br.org.edu.ifrn.auditoria;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuditoriaConsumerTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final Channel canal = mock(Channel.class);
    private final AuditoriaConsumer service = new AuditoriaConsumer(jdbc, new ObjectMapper());

    @Test
    void mensagemJsonGravaEConfirma() throws Exception {
        String json = "{\"entidade\":\"CARRO\",\"tipoOperacao\":\"CADASTRO\","
                + "\"usuarioId\":2,\"usuarioNome\":\"Admin\",\"referenciaId\":11,"
                + "\"detalhes\":\"Carro registrado\"}";
        service.receber(json.getBytes(StandardCharsets.UTF_8), canal, 10L);
        verify(jdbc).update(anyString(), eq(2L), eq("Admin"), eq("CARRO"),
                eq("CADASTRO"), eq(11L), eq("Carro registrado"), any());
        verify(canal).basicAck(10L, false);
    }

    @Test
    void textoLegadoEValido() throws Exception {
        service.receber("Gol,45000.0".getBytes(StandardCharsets.UTF_8), canal, 11L);
        verify(jdbc).update(anyString(), isNull(), eq("Dupla RabbitMQ"), eq("CARRO"),
                eq("OPERACAO_TEXTO"), isNull(), eq("Gol,45000.0"), any());
        verify(canal).basicAck(11L, false);
    }

    @Test
    void mensagemInvalidaNaoChegaAoBanco() throws Exception {
        service.receber("{nao eh json".getBytes(StandardCharsets.UTF_8), canal, 12L);
        verifyNoInteractions(jdbc);
        verify(canal).basicReject(12L, false);
    }

    @Test
    void falhaBancoDevolveMensagemParaFila() throws Exception {
        when(jdbc.update(anyString(), any(Object[].class))).thenThrow(new DataAccessResourceFailureException("db"));
        service.receber("evento".getBytes(StandardCharsets.UTF_8), canal, 13L);
        verify(canal).basicNack(13L, false, true);
        verify(canal, never()).basicAck(anyLong(), anyBoolean());
    }
}
