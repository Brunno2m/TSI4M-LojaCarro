package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.AgendamentoCriacaoRequest;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoResponse;
import br.org.edu.ifrn.LojaCarro.dto.DisponibilidadeResponse;
import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarTesteDrive;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.TesteDrive;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.TesteDriveRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
public class AgendamentoService {

    private static final Logger log = LoggerFactory.getLogger(AgendamentoService.class);
    private static final int MINUTOS = 30;
    private static final Set<String> STATUS_ATIVOS = Set.of("CONFIRMADO", "EM_ANDAMENTO");

    private final CarroRepository carroRepository;
    private final UsuarioRepository usuarioRepository;
    private final TesteDriveRepository agendamentoRepository;
    private final EnviarTesteDrive enviarTesteDrive;
    private final LocalTime abertura;
    private final LocalTime fechamento;
    private final boolean atendeSabado;
    private final boolean atendeDomingo;

    public AgendamentoService(
            CarroRepository carroRepository,
            UsuarioRepository usuarioRepository,
            TesteDriveRepository agendamentoRepository,
            EnviarTesteDrive enviarTesteDrive,
            @Value("${app.loja.abertura:08:00}") String abertura,
            @Value("${app.loja.fechamento:18:00}") String fechamento,
            @Value("${app.loja.sabado:true}") boolean atendeSabado,
            @Value("${app.loja.domingo:false}") boolean atendeDomingo) {
        this.carroRepository = carroRepository;
        this.usuarioRepository = usuarioRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.enviarTesteDrive = enviarTesteDrive;
        this.abertura = LocalTime.parse(abertura);
        this.fechamento = LocalTime.parse(fechamento);
        this.atendeSabado = atendeSabado;
        this.atendeDomingo = atendeDomingo;
        if (!this.abertura.isBefore(this.fechamento)) {
            throw new IllegalArgumentException("O horario de abertura deve ser anterior ao fechamento.");
        }
    }

    // Apenas uma consulta informativa. A verificacao decisiva ocorre na gravacao,
    // dentro da transacao e com bloqueio pessimista sobre a linha do veiculo.
    @Transactional(readOnly = true)
    public DisponibilidadeResponse consultarDisponibilidade(Long carroId, LocalDateTime inicio) {
        validarIdentificador(carroId);
        LocalDateTime fim = calcularFim(inicio);
        String motivo = motivoHorario(inicio, fim);
        if (motivo != null) {
            return new DisponibilidadeResponse(carroId, inicio, fim, false, motivo);
        }
        Carro carro = carroRepository.findById(carroId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Veiculo nao encontrado."));
        if (!"DISPONIVEL".equals(carro.getSituacao())) {
            return new DisponibilidadeResponse(carroId, inicio, fim, false,
                    "VEICULO_INDISPONIVEL");
        }
        boolean conflito = agendamentoRepository.existeConflito(
                carroId, inicio, fim, STATUS_ATIVOS);
        return new DisponibilidadeResponse(carroId, inicio, fim, !conflito,
                conflito ? "HORARIO_OCUPADO" : "LIVRE");
    }

    // READ_COMMITTED evita um snapshot antigo do MySQL REPEATABLE_READ depois de esperar o lock.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AgendamentoResponse agendar(Long clienteId, AgendamentoCriacaoRequest dados) {
        if (dados == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe os dados do agendamento.");
        }
        validarIdentificador(dados.carroId());
        LocalDateTime fim = calcularFim(dados.inicio());
        String motivo = motivoHorario(dados.inicio(), fim);
        if (motivo != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Horario invalido para agendamento: " + motivo);
        }
        Usuario cliente = usuarioRepository.findById(clienteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Usuario nao encontrado."));
        if (!Boolean.TRUE.equals(cliente.getAtivo()) || !"CLIENTE".equals(cliente.getCargo())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Somente clientes ativos podem agendar.");
        }

        // O lock da linha do carro serializa reservas concorrentes do mesmo veiculo.
        Carro carro = carroRepository.buscarParaAgendamento(dados.carroId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Veiculo nao encontrado."));
        if (!"DISPONIVEL".equals(carro.getSituacao())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Veiculo vendido ou inativo.");
        }
        if (agendamentoRepository.existeConflito(carro.getId(), dados.inicio(), fim, STATUS_ATIVOS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ja existe um Test Drive para esse veiculo no horario selecionado.");
        }
        TesteDrive agendamento = new TesteDrive();
        agendamento.setUsuario(cliente);
        agendamento.setCarro(carro);
        agendamento.setDataHora(dados.inicio()); // A entidade calcula os 30 minutos.
        agendamento.setStatus("CONFIRMADO");
        TesteDrive salvo = agendamentoRepository.save(agendamento);
        auditarAposCommit("AGENDAMENTO", salvo, cliente.getId(), cliente.getNome(), "CLIENTE");
        return converter(salvo);
    }

    @Transactional(readOnly = true)
    public List<AgendamentoResponse> listarMeus(Long usuarioId) {
        validarIdentificador(usuarioId);
        return agendamentoRepository.findByUsuario_IdOrderByDataHoraDesc(usuarioId)
                .stream().map(this::converter).toList();
    }

    @Transactional(readOnly = true)
    public List<AgendamentoResponse> listarAdministrativo(LocalDate data, Long carroId) {
        if (carroId != null) validarIdentificador(carroId);
        return agendamentoRepository.findAllByOrderByDataHoraDesc()
                .stream()
                .filter(a -> data == null || a.getDataHora().toLocalDate().equals(data))
                .filter(a -> carroId == null || Objects.equals(a.getCarroId(), carroId))
                .map(this::converter).toList();
    }

    @Transactional(readOnly = true)
    public AgendamentoResponse buscar(Long id, Long usuarioId, boolean admin) {
        TesteDrive a = buscarObrigatorio(id);
        exigirDonoOuAdmin(a, usuarioId, admin);
        return converter(a);
    }

    @Transactional
    public AgendamentoResponse cancelar(Long id, Long usuarioId, String nome, boolean admin) {
        TesteDrive referencia = buscarObrigatorio(id);
        exigirDonoOuAdmin(referencia, usuarioId, admin);
        bloquearCarro(referencia.getCarroId());
        TesteDrive a = buscarBloqueado(id);
        exigirDonoOuAdmin(a, usuarioId, admin);
        if (!"CONFIRMADO".equals(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Apenas agendamentos confirmados podem ser cancelados.");
        }
        if (!a.getDataHora().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Apenas agendamentos futuros podem ser cancelados.");
        }
        a.setStatus("CANCELADO");
        a.setCanceladoEm(LocalDateTime.now());
        TesteDrive salvo = agendamentoRepository.save(a);
        auditarAposCommit("CANCELAMENTO", salvo, usuarioId, nome, admin ? "ADMIN" : "CLIENTE");
        return converter(salvo);
    }

    @Transactional
    public AgendamentoResponse iniciar(Long id, Long adminId, String adminNome) {
        TesteDrive referencia = buscarObrigatorio(id);
        bloquearCarro(referencia.getCarroId());
        TesteDrive a = buscarBloqueado(id);
        if (!"CONFIRMADO".equals(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Somente Test Drives confirmados podem ser iniciados.");
        }
        if (LocalDateTime.now().isBefore(a.getDataHora())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O Test Drive ainda nao chegou ao horario de inicio.");
        }
        if (agendamentoRepository.existeTesteEmAndamento(a.getCarroId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este veiculo ja esta em Test Drive.");
        }
        a.setStatus("EM_ANDAMENTO");
        TesteDrive salvo = agendamentoRepository.save(a);
        auditarAposCommit("INICIO", salvo, adminId, adminNome, "ADMIN");
        return converter(salvo);
    }

    @Transactional
    public AgendamentoResponse concluir(Long id, Long adminId, String adminNome) {
        TesteDrive referencia = buscarObrigatorio(id);
        bloquearCarro(referencia.getCarroId());
        TesteDrive a = buscarBloqueado(id);
        if (!"EM_ANDAMENTO".equals(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Somente Test Drives em andamento podem ser concluidos.");
        }
        a.setStatus("REALIZADO");
        TesteDrive salvo = agendamentoRepository.save(a);
        auditarAposCommit("REALIZACAO", salvo, adminId, adminNome, "ADMIN");
        return converter(salvo);
    }

    private TesteDrive buscarObrigatorio(Long id) {
        validarIdentificador(id);
        return agendamentoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Agendamento nao encontrado."));
    }

    private TesteDrive buscarBloqueado(Long id) {
        return agendamentoRepository.buscarParaAtualizacao(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Agendamento nao encontrado."));
    }

    private void bloquearCarro(Long carroId) {
        carroRepository.buscarParaAgendamento(carroId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Veiculo nao encontrado."));
    }

    private void exigirDonoOuAdmin(TesteDrive a, Long usuarioId, boolean admin) {
        if (!admin && !Objects.equals(a.getUsuarioId(), usuarioId)) {
            // 404 evita revelar a outros clientes a existencia de reservas privadas.
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Agendamento nao encontrado.");
        }
    }

    private void validarIdentificador(Long id) {
        if (id == null || id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Identificador invalido.");
        }
    }

    private LocalDateTime calcularFim(LocalDateTime inicio) {
        if (inicio == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe a data e o horario de inicio.");
        }
        return inicio.plusMinutes(MINUTOS);
    }

    private String motivoHorario(LocalDateTime inicio, LocalDateTime fim) {
        if (!inicio.isAfter(LocalDateTime.now())) return "DATA_PASSADA";
        DayOfWeek dia = inicio.getDayOfWeek();
        if ((dia == DayOfWeek.SATURDAY && !atendeSabado)
                || (dia == DayOfWeek.SUNDAY && !atendeDomingo)) {
            return "LOJA_FECHADA_NESTE_DIA";
        }
        if (inicio.toLocalTime().isBefore(abertura)
                || fim.toLocalTime().isAfter(fechamento)
                || !inicio.toLocalDate().equals(fim.toLocalDate())) {
            return "FORA_DO_HORARIO_DE_FUNCIONAMENTO";
        }
        return null;
    }

    private AgendamentoResponse converter(TesteDrive a) {
        return new AgendamentoResponse(
                a.getId(), a.getUsuarioId(), a.getClienteNome(),
                a.getCarroId(), a.getCarro().getMarca(), a.getCarroModelo(),
                a.getDataHora(), a.getFim(), a.getStatus(), a.getCanceladoEm());
    }

    private void auditarAposCommit(String acao, TesteDrive a,
                                   Long atorId, String atorNome, String perfil) {
        LogOperacaoDTO dto = new LogOperacaoDTO(
                "TESTE_DRIVE", acao, a.getId(), 0.0, atorId,
                atorNome != null ? atorNome : "Sistema", perfil,
                acao + " de Test Drive ID " + a.getId() + " para veiculo ID " + a.getCarroId());
        dto.setCarroId(a.getCarroId());
        dto.setCarroModelo(a.getCarroModelo());

        Runnable publicar = () -> {
            try {
                enviarTesteDrive.enviar(dto);
            } catch (RuntimeException e) {
                // O CRUD ja foi persistido; indisponibilidade do RabbitMQ nao altera a resposta.
                log.warn("Falha no envio da auditoria do agendamento {}", a.getId());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { publicar.run(); }
            });
        } else {
            publicar.run(); // Facilita testes unitarios sem transacao real.
        }
    }
}
