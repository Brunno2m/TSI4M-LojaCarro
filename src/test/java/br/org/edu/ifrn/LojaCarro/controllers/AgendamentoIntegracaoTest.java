package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.mensageria.EnviarTesteDrive;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarUsuario;
import br.org.edu.ifrn.LojaCarro.model.Carro;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.CarroRepository;
import br.org.edu.ifrn.LojaCarro.repository.TesteDriveRepository;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:agendamento_it;DB_CLOSE_DELAY=-1;MODE=MySQL",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret-base64=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "app.admin.bootstrap.enabled=false",
        "app.rabbitmq.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.listener.direct.auto-startup=false"
})
class AgendamentoIntegracaoTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired CarroRepository carros;
    @Autowired TesteDriveRepository agendamentos;
    @Autowired PasswordEncoder encoder;

    @MockitoBean EnviarTesteDrive enviarTesteDrive;
    @MockitoBean EnviarUsuario enviarUsuario;

    private Usuario cliente;
    private Usuario outroCliente;
    private Usuario admin;
    private Carro carro;

    private LocalDateTime horario() {
        return LocalDateTime.now().with(TemporalAdjusters.next(DayOfWeek.TUESDAY))
                .withHour(10).withMinute(0).withSecond(0).withNano(0);
    }

    @BeforeEach
    void prepararBanco() {
        agendamentos.deleteAll();
        carros.deleteAll();
        usuarios.deleteAll();

        cliente = criarUsuario("Cliente A", "cliente.a@exemplo.com", "CLIENTE");
        outroCliente = criarUsuario("Cliente B", "cliente.b@exemplo.com", "CLIENTE");
        admin = criarUsuario("Administrador", "admin@exemplo.com", "ADMIN");

        Carro novo = new Carro();
        novo.setMarca("Toyota"); novo.setModelo("Corolla");
        novo.setAno(2023); novo.setAnoModelo(2024); novo.setCor("Prata");
        novo.setQuilometragem(25000L); novo.setTipoCombustivel("FLEX");
        novo.setTipoTransmissao("AUTOMATICO"); novo.setPreco(100000.0);
        novo.setDescricao("Veiculo de teste"); novo.setSituacao("DISPONIVEL");
        novo.setFotoPrincipal("IMG/teste.jpg");
        carro = carros.saveAndFlush(novo);
    }

    private Usuario criarUsuario(String nome, String email, String perfil) {
        Usuario u = new Usuario();
        u.setNome(nome); u.setLogin(email); u.setSenha(encoder.encode("SenhaTeste123"));
        u.setCargo(perfil); u.setAtivo(true);
        return usuarios.saveAndFlush(u);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor jwtCliente(Usuario usuario) {
        return jwt().jwt(j -> j.subject(usuario.getId().toString())
                        .claim("perfil", "CLIENTE").claim("nome", usuario.getNome()))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor jwtAdmin() {
        return jwt().jwt(j -> j.subject(admin.getId().toString())
                        .claim("perfil", "ADMIN").claim("nome", admin.getNome()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private String pedido(LocalDateTime inicio) throws Exception {
        return json.writeValueAsString(Map.of("carroId", carro.getId(), "inicio", inicio.toString()));
    }

    @Test
    void endpointProtegidoSemTokenRetorna401() throws Exception {
        mvc.perform(post("/api/agendamentos").contentType(MediaType.APPLICATION_JSON)
                .content(pedido(horario()))).andExpect(status().isUnauthorized());
    }

    @Test
    void loginRealGeraTokenJwt() throws Exception {
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "email", cliente.getLogin(), "senha", "SenhaTeste123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.usuario.perfil").value("CLIENTE"));
    }

    @Test
    void cadastrarAgendamentoPersisteNoH2() throws Exception {
        mvc.perform(post("/api/agendamentos").with(jwtCliente(cliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMADO"))
                .andExpect(jsonPath("$.usuarioId").value(cliente.getId()));
        assertEquals(1, agendamentos.count());
    }

    @Test
    void agendamentoConflitanteRetorna409() throws Exception {
        var primeiro = post("/api/agendamentos").with(jwtCliente(cliente))
                .contentType(MediaType.APPLICATION_JSON).content(pedido(horario()));
        mvc.perform(primeiro).andExpect(status().isCreated());
        mvc.perform(post("/api/agendamentos").with(jwtCliente(outroCliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isConflict());
        assertEquals(1, agendamentos.count());
    }

    @Test
    void cancelarLiberaHorarioParaOutroCliente() throws Exception {
        mvc.perform(post("/api/agendamentos").with(jwtCliente(cliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isCreated());
        Long id = agendamentos.findAll().get(0).getId();
        mvc.perform(patch("/api/agendamentos/{id}/cancelar", id).with(jwtCliente(cliente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));
        assertEquals("CANCELADO", agendamentos.findById(id).orElseThrow().getStatus());
        mvc.perform(get("/api/agendamentos/disponibilidade")
                        .param("carroId", carro.getId().toString())
                        .param("inicio", horario().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(true));
        mvc.perform(post("/api/agendamentos").with(jwtCliente(outroCliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isCreated());
        assertEquals(2, agendamentos.count());
    }

    @Test
    void clienteNaoPodeConsultarReservaAlheia() throws Exception {
        mvc.perform(post("/api/agendamentos").with(jwtCliente(cliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isCreated());
        Long id = agendamentos.findAll().get(0).getId();
        mvc.perform(get("/api/agendamentos/{id}", id).with(jwtCliente(outroCliente)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/agendamentos/meus").with(jwtCliente(outroCliente)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void administradorListaAgendamentosMasClienteNaoPode() throws Exception {
        mvc.perform(get("/api/agendamentos/admin").with(jwtCliente(cliente)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/agendamentos/admin").with(jwtAdmin()))
                .andExpect(status().isOk());
    }

    @Test
    void administradorNaoPodeReservarComoCliente() throws Exception {
        mvc.perform(post("/api/agendamentos").with(jwtAdmin())
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isForbidden());
    }

    @Test
    void veiculoVendidoNaoPodeSerReservado() throws Exception {
        carro.setSituacao("VENDIDO");
        carros.saveAndFlush(carro);
        mvc.perform(post("/api/agendamentos").with(jwtCliente(cliente))
                        .contentType(MediaType.APPLICATION_JSON).content(pedido(horario())))
                .andExpect(status().isConflict());
    }
}
