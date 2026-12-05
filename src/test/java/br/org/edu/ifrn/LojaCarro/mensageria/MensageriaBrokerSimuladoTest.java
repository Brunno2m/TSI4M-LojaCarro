package br.org.edu.ifrn.LojaCarro.mensageria;

import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.model.LogOperacao;
import br.org.edu.ifrn.LojaCarro.repository.LogOperacaoRepository;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.CancelCallback;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import com.rabbitmq.client.DeliverCallback;
import com.rabbitmq.client.Delivery;
import com.rabbitmq.client.Envelope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.Mockito.*;

/**
 * Exercita o caminho de mensageria HABILITADA sem fazer conexao de rede.
 *
 * Executar em uma JVM separada com RABBITMQ_ENABLED=true, RABBITMQ_USER e
 * RABBITMQ_PASSWORD ficticios. ConnectionFactory e interceptada pelo Mockito.
 * Na execucao normal (RABBITMQ_ENABLED=false), estes testes sao ignorados.
 */
@EnabledIfEnvironmentVariable(named = "RABBITMQ_ENABLED", matches = "(?i)true")
class MensageriaBrokerSimuladoTest {

    private Connection connection;
    private Channel channel;
    private LogOperacaoRepository repository;
    private Receber receptor;
    private MockedConstruction<ConnectionFactory> factories;

    @BeforeEach
    void preparar() {
        assertTrue(Enviar.ENABLED, "Execute esta classe com RABBITMQ_ENABLED=true");
        assertFalse(Enviar.USER.isBlank(), "Defina um usuario de TESTE ficticio");
        assertFalse(Enviar.PASS.isBlank(), "Defina uma senha de TESTE ficticia");
        connection = mock(Connection.class);
        channel = mock(Channel.class);
        repository = mock(LogOperacaoRepository.class);
        receptor = new Receber();
        receptor.setLogOperacaoRepository(repository);
        try {
            when(connection.createChannel()).thenReturn(channel);
        } catch (IOException e) {
            fail(e);
        }
        factories = mockConstruction(ConnectionFactory.class, (factory, context) ->
                when(factory.newConnection()).thenReturn(connection));
    }

    @AfterEach
    void limpar() {
        // Fecha os canais simulados e limpa o repositorio estatico antes de outro teste.
        receptor.encerrarConsumidor();
        factories.close();
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8);
    }

    private static Delivery entrega(long tag, String corpo) {
        return new Delivery(new Envelope(tag, false, "", "fila-teste"),
                new AMQP.BasicProperties(), bytes(corpo));
    }

    @Test
    void publicaMensagemPersistenteNaFilaInformada() throws Exception {
        Enviar.enviarMensagem("auditoria-test-drive", "fila-unidade");
        verify(channel).queueDeclare("fila-unidade", true, false, false, null);
        verify(channel).confirmSelect();
        verify(channel).basicPublish(eq(""), eq("fila-unidade"),
                eq(com.rabbitmq.client.MessageProperties.PERSISTENT_BASIC),
                aryEq(bytes("auditoria-test-drive")));
        verify(channel).waitForConfirmsOrDie(3000);
    }

    @Test
    void publicaComFallbackDaFilaPadraoEIgnoraConteudoVazio() throws Exception {
        Enviar.enviarMensagem("registro", null);
        Enviar.enviarMensagem("registro2", "  ");
        Enviar.enviarMensagem("", "fila-unidade");
        Enviar.enviarMensagem("  ", "fila-unidade");
        verify(channel, times(2)).queueDeclare(Enviar.DEFAULT_QUEUE, true, false, false, null);
        verify(channel, times(2)).basicPublish(eq(""), eq(Enviar.DEFAULT_QUEUE), any(), any(byte[].class));
    }

    @Test
    void publicaAuditoriaDeVeiculoUsuarioETesteDrive() throws Exception {
        Enviar.enviarLogCarro(10L, "Edge", 2024, 120000.0, "CADASTRO", "Admin");
        Enviar.enviarLogTesteDrive(20L, "Cliente", "Edge", "2027-01-04 10:00",
                "CONFIRMADO", "AGENDAMENTO", "Admin");
        Enviar.enviarLogUsuario(30L, "Ana", "CLIENTE", "ana@example.test", "CADASTRO", "Admin");
        Enviar instancia = new Enviar();
        instancia.enviarLogEntidade("TESTE_DRIVE", "CANCELAMENTO", 22L, 0.0, 4L,
                "Cliente", "CLIENTE", "Reserva cancelada");
        instancia.enviar("mensagem-direta");
        instancia.enviar(new LogOperacaoDTO("CARRO", "EDICAO", 4L, 0.0,
                1L, "Admin", "ADMIN", "Atualizacao"), "outra-fila");
        verify(channel, times(6)).basicPublish(anyString(), anyString(), any(), any(byte[].class));
    }

    @Test
    void wrappersDeMensageriaGeramEventosParaTodosOsModulos() throws Exception {
        EnviarCarro.enviarCadastro(10L, "Edge", 2024, 120000.0, "Admin");
        EnviarCarro.enviarAtualizacao(10L, "Edge", 2024, 125000.0, "Admin");
        EnviarCarro.enviarExclusao(10L, "Edge", "Admin");
        EnviarUsuario.enviarCadastro(11L, "Ana", "CLIENTE", "ana@example.test", "Admin");
        EnviarUsuario.enviarAtualizacao(11L, "Ana", "CLIENTE", "ana@example.test", "Admin");
        EnviarUsuario.enviarExclusao(11L, "Ana", "CLIENTE", "Admin");
        EnviarTesteDrive.enviarAgendamento(12L, "Ana", "Edge", "2027-01-04 10:00", "Admin");
        EnviarTesteDrive.enviarStatus(12L, "Ana", "Edge", "EM_ANDAMENTO", "Admin");
        EnviarTesteDrive.enviarCancelamento(12L, "Ana", "Edge", "Admin");
        verify(channel, times(9)).basicPublish(anyString(), anyString(), any(), any(byte[].class));
    }

    @Test
    void falhaDeConexaoEhTratadaSemDerrubarOperacao() throws Exception {
        for (ConnectionFactory factory : factories.constructed()) {
            reset(factory);
            when(factory.newConnection()).thenThrow(new IOException("broker indisponivel"));
        }
        // Novo mock de ConnectionFactory sera configurado quando for criado.
        factories.close();
        factories = mockConstruction(ConnectionFactory.class, (factory, context) ->
                when(factory.newConnection()).thenThrow(new IOException("broker indisponivel")));
        assertDoesNotThrow(() -> Enviar.enviarMensagem("evento", "fila-falha"));
        verifyNoInteractions(channel);
    }

    @Test
    void consumidorProcessaMensagemConfirmaAckEUsaRepository() throws Exception {
        when(repository.save(any(LogOperacao.class))).thenAnswer(i -> {
            LogOperacao log = i.getArgument(0);
            log.setId(88L);
            return log;
        });
        Receber.lerMensagem();
        ArgumentCaptor<DeliverCallback> captor = ArgumentCaptor.forClass(DeliverCallback.class);
        verify(channel).basicConsume(eq(Receber.QUEUE_NAME), eq(false),
                captor.capture(), any(CancelCallback.class));
        DeliverCallback callback = captor.getValue();
        callback.handle("consumer", entrega(11, "{\"entidade\":\"TESTE_DRIVE\",\"tipoOperacao\":\"CADASTRO\",\"detalhes\":\"Novo agendamento\"}"));
        verify(repository).save(any(LogOperacao.class));
        verify(channel).basicAck(11L, false);
        verify(channel).basicQos(1);
    }

    @Test
    void consumidorRejeitaMensagemInvalidaENackEmFalhaDePersistencia() throws Exception {
        Receber.lerMensagem();
        ArgumentCaptor<DeliverCallback> captor = ArgumentCaptor.forClass(DeliverCallback.class);
        verify(channel).basicConsume(eq(Receber.QUEUE_NAME), eq(false),
                captor.capture(), any(CancelCallback.class));
        DeliverCallback callback = captor.getValue();
        callback.handle("consumer", entrega(17, "{invalido"));
        callback.handle("consumer", entrega(18, "   "));
        verify(channel).basicReject(17L, false);
        verify(channel).basicReject(18L, false);
        when(repository.save(any(LogOperacao.class))).thenThrow(new IllegalStateException("banco indisponivel"));
        callback.handle("consumer", entrega(19, "{\"entidade\":\"TESTE_DRIVE\"}"));
        verify(channel).basicNack(19L, false, true);
    }

    @Test
    void consumidorImpedeSegundaInscricaoEnquantoCanalEstaAberto() throws Exception {
        when(connection.isOpen()).thenReturn(true);
        when(channel.isOpen()).thenReturn(true);
        Receber.lerMensagem();
        Receber.lerMensagem();
        verify(channel, times(1)).basicConsume(eq(Receber.QUEUE_NAME), eq(false),
                any(DeliverCallback.class), any(CancelCallback.class));
    }


    @Test
    void consumidorRespondeAoDesafioDeControleSemPersistirAuditoria() throws Exception {
        // O comando de medicao define estas duas variaveis apenas nesta segunda fase.
        String filaResposta = System.getenv("RABBITMQ_REPLY_QUEUE");
        String token = System.getenv("RABBITMQ_CHALLENGE_TOKEN");
        assertNotNull(filaResposta);
        assertNotNull(token);
        Receber.lerMensagem();
        ArgumentCaptor<DeliverCallback> captor = ArgumentCaptor.forClass(DeliverCallback.class);
        verify(channel).basicConsume(eq(Receber.QUEUE_NAME), eq(false),
                captor.capture(), any(CancelCallback.class));
        captor.getValue().handle("consumer", entrega(25, filaResposta + "," + token));
        verify(channel).basicAck(25L, false);
        verify(channel).basicPublish(eq(""), eq(filaResposta), any(), aryEq(bytes("true")));
        verifyNoInteractions(repository);
    }

    @Test
    void consumidorCaiParaFilaDiretaQuandoExchangeNaoDisponivel() throws Exception {
        Channel segundoCanal = mock(Channel.class);
        when(connection.createChannel()).thenReturn(channel, segundoCanal);
        when(channel.isOpen()).thenReturn(false);
        when(channel.exchangeDeclare(eq(Receber.QUEUE_NAME), eq("direct"),
                eq(true), eq(false), isNull())).thenThrow(new IOException("exchange bloqueada"));
        Receber.lerMensagem();
        verify(segundoCanal).queueDeclare(Receber.QUEUE_NAME, true, false, false, null);
        verify(segundoCanal).basicConsume(eq(Receber.QUEUE_NAME), eq(false),
                any(DeliverCallback.class), any(CancelCallback.class));
    }

    @Test
    void consumidorTrataErroDeConexaoComoIOException() throws Exception {
        factories.close();
        factories = mockConstruction(ConnectionFactory.class, (factory, context) ->
                when(factory.newConnection()).thenThrow(new IOException("falha simulada")));
        assertThrows(IOException.class, Receber::lerMensagem);
        assertDoesNotThrow(receptor::iniciarConsumidor);
    }
}
