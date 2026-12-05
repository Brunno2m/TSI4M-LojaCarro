package br.org.edu.ifrn.auditoria;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;

@Component
public class AuditoriaConsumer {
    private static final Logger log = LoggerFactory.getLogger(AuditoriaConsumer.class);
    private static final int LIMITE_BYTES = 60000;
    private static final String SQL = """
        INSERT INTO log_operacao
        (usuario_id, usuario_nome, entidade, acao, referencia_id, detalhes, data_hora)
        VALUES (?, ?, ?, ?, ?, ?, ?)
        """;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AuditoriaConsumer(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @RabbitListener(queues = "${app.auditoria.fila:brunno}")
    public void receber(byte[] body, Channel channel,
                         @Header(AmqpHeaders.DELIVERY_TAG) long entrega) throws IOException {
        try {
            Registro registro = converter(body);
            jdbc.update(SQL, registro.usuarioId(), registro.usuarioNome(),
                    registro.entidade(), registro.acao(), registro.referenciaId(),
                    registro.detalhes(), Timestamp.valueOf(LocalDateTime.now()));
            channel.basicAck(entrega, false);
            log.info("[AUDITORIA] Evento gravado: {} / {}", registro.entidade(), registro.acao());
        } catch (IllegalArgumentException e) {
            log.warn("[AUDITORIA] Mensagem invalida rejeitada: {}", e.getMessage());
            channel.basicReject(entrega, false);
        } catch (DataAccessException e) {
            log.error("[AUDITORIA] Banco indisponivel; evento devolvido a fila: {}", e.getClass().getSimpleName());
            channel.basicNack(entrega, false, true);
        }
    }

    Registro converter(byte[] body) {
        if (body == null || body.length == 0 || body.length > LIMITE_BYTES) {
            throw new IllegalArgumentException("mensagem vazia ou acima de 60 KB");
        }
        String mensagem = new String(body, StandardCharsets.UTF_8).trim();
        if (mensagem.isEmpty()) throw new IllegalArgumentException("mensagem vazia");
        if (!mensagem.startsWith("{")) {
            return new Registro(null, "Dupla RabbitMQ", "CARRO", "OPERACAO_TEXTO", null, mensagem);
        }
        try {
            JsonNode node = mapper.readTree(mensagem);
            if (node == null || !node.isObject()) {
                throw new IllegalArgumentException("objeto JSON obrigatorio");
            }
            return new Registro(
                primeiroLong(node, "usuarioId", "idUsuario", "userId", "usuario_id"),
                limitado(primeiroTexto(node, "usuarioNome", "nomeUsuario", "usuario", "user", "usuario_nome"), "Dupla RabbitMQ", 120),
                limitado(primeiroTexto(node, "entidade", "modulo", "recurso", "origem"), "CARRO", 40),
                limitado(primeiroTexto(node, "tipoOperacao", "tipo", "operacao", "acao", "tipo_operacao"), "OPERACAO", 50),
                primeiroLong(node, "referenciaId", "carroId", "id", "carId", "idCarro", "referencia_id"),
                primeiroTexto(node, "detalhes", "mensagem", "descricao", "msg", "obs") != null
                    ? primeiroTexto(node, "detalhes", "mensagem", "descricao", "msg", "obs") : mensagem
            );
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("JSON invalido", e);
        }
    }

    private static String primeiroTexto(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.get(campo);
            if (valor != null && !valor.isNull() && valor.isValueNode()) {
                String texto = valor.asText().trim();
                if (!texto.isBlank()) return texto;
            }
        }
        return null;
    }

    private static Long primeiroLong(JsonNode node, String... campos) {
        for (String campo : campos) {
            JsonNode valor = node.get(campo);
            if (valor != null && !valor.isNull()) {
                try { return Long.valueOf(valor.asText().trim()); }
                catch (NumberFormatException ignored) { /* proximo campo */ }
            }
        }
        return null;
    }

    private static String limitado(String valor, String padrao, int limite) {
        String v = (valor == null || valor.isBlank()) ? padrao : valor;
        return v.codePointCount(0, v.length()) <= limite ? v : v.substring(0, v.offsetByCodePoints(0, limite));
    }

    record Registro(Long usuarioId, String usuarioNome, String entidade,
                    String acao, Long referenciaId, String detalhes) { }
}
