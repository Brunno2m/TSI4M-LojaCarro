package br.org.edu.ifrn.LojaCarro.services;

import br.org.edu.ifrn.LojaCarro.dto.LogOperacaoDTO;
import br.org.edu.ifrn.LojaCarro.mensageria.EnviarUsuario;
import br.org.edu.ifrn.LojaCarro.model.Usuario;
import br.org.edu.ifrn.LojaCarro.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UsuarioServiceCoberturaAdicionalTest {
    UsuarioRepository repo;
    EnviarUsuario auditoria;
    PasswordEncoder encoder;
    UsuarioService service;
    @BeforeEach void preparar() {
        repo=mock(UsuarioRepository.class);
        auditoria=mock(EnviarUsuario.class);
        encoder=mock(PasswordEncoder.class);
        service=new UsuarioService();
        ReflectionTestUtils.setField(service,"usuarioRepository",repo);
        ReflectionTestUtils.setField(service,"enviarUsuario",auditoria);
        ReflectionTestUtils.setField(service,"passwordEncoder",encoder);
    }
    private Usuario cliente(boolean ativo) {
        Usuario u=new Usuario();u.setId(7L);u.setNome("Cliente");u.setLogin("pessoa@teste.com");
        u.setCargo("CLIENTE");u.setSenha("hash");u.setAtivo(ativo);return u;
    }
    private void status(int esperado,Runnable executar) {
        var ex=assertThrows(ResponseStatusException.class,executar::run);
        assertEquals(esperado,ex.getStatusCode().value());
    }
    @Test void consultasBasicasEIdsInvalidos() {
        assertTrue(service.findById(null).isEmpty());
        assertTrue(service.findById(0L).isEmpty());
        assertTrue(service.findByLogin(" ").isEmpty());
        when(repo.findById(7L)).thenReturn(Optional.of(cliente(true)));
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.of(cliente(true)));
        when(repo.findAll()).thenReturn(List.of(cliente(true)));
        assertEquals("Cliente",service.buscarNomePorId(7L));
        assertEquals("Usuário desconhecido",service.buscarNomePorId(99L));
        assertTrue(service.findByLogin(" PESSOA@TESTE.COM ").isPresent());
        assertEquals(1,service.findAll().size());
    }
    @Test void validaNomeObrigatorioELimite() {
        status(400,()->service.cadastrarCliente(null,"pessoa@teste.com","SenhaSegura123"));
        status(400,()->service.cadastrarCliente("  ","pessoa@teste.com","SenhaSegura123"));
        status(400,()->service.cadastrarCliente("A".repeat(121),"pessoa@teste.com","SenhaSegura123"));
        verifyNoInteractions(repo);
    }
    @Test void validaEmailObrigatorioEFormato() {
        status(400,()->service.cadastrarCliente("Pessoa",null,"SenhaSegura123"));
        status(400,()->service.cadastrarCliente("Pessoa","email-invalido","SenhaSegura123"));
        status(400,()->service.cadastrarCliente("Pessoa","a".repeat(161)+"@teste.com","SenhaSegura123"));
        verifyNoInteractions(repo);
    }
    @Test void validaSenhaObrigatoriaETamanho() {
        status(400,()->service.cadastrarCliente("Pessoa","pessoa@teste.com",null));
        status(400,()->service.cadastrarCliente("Pessoa","pessoa@teste.com","123"));
        status(400,()->service.cadastrarCliente("Pessoa","pessoa@teste.com","é".repeat(40)));
        verifyNoInteractions(repo);
    }
    @Test void cadastroAdministradorDefinePerfilESalvaHash() {
        when(repo.findByLogin("admin@teste.com")).thenReturn(Optional.empty());
        when(encoder.encode("SenhaSegura123")).thenReturn("hash");
        when(repo.save(any(Usuario.class))).thenAnswer(i->{Usuario u=i.getArgument(0);u.setId(8L);return u;});
        Usuario u=service.cadastrarAdministrador(" Admin "," ADMIN@TESTE.COM ","SenhaSegura123");
        assertEquals("ADMIN",u.getCargo());
        assertEquals("admin@teste.com",u.getLogin());
        assertEquals("Admin",u.getNome());
        assertEquals("hash",u.getSenha());
        verify(auditoria).enviar(any(LogOperacaoDTO.class));
    }
    @Test void conflitoDeChaveUnicaDuranteGravacaoVira409() {
        when(repo.findByLogin("pessoa@teste.com"))
                .thenReturn(Optional.empty(),Optional.of(cliente(true)));
        when(repo.save(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("unique"));
        status(409,()->service.cadastrarCliente("Pessoa","pessoa@teste.com","SenhaSegura123"));
    }
    @Test void erroDeBancoDiferenteDeDuplicidadeEhPropagado() {
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.empty());
        when(repo.save(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("banco indisponivel"));
        assertThrows(DataIntegrityViolationException.class,
                ()->service.cadastrarCliente("Pessoa","pessoa@teste.com","SenhaSegura123"));
    }
    @Test void indisponibilidadeDeAuditoriaNaoCancelaCadastro() {
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.empty());
        when(encoder.encode("SenhaSegura123")).thenReturn("hash");
        when(repo.save(any(Usuario.class))).thenAnswer(i->{Usuario u=i.getArgument(0);u.setId(9L);return u;});
        doThrow(new RuntimeException("broker indisponivel")).when(auditoria).enviar(any(LogOperacaoDTO.class));
        assertEquals(9L,service.cadastrarCliente("Pessoa","pessoa@teste.com","SenhaSegura123").getId());
    }
    @Test void loginInvalidoNaoConsultaBanco() {
        assertTrue(service.autenticar(null,"senha").isEmpty());
        assertTrue(service.autenticar(" ","senha").isEmpty());
        assertTrue(service.autenticar("pessoa@teste.com",null).isEmpty());
        assertTrue(service.autenticar("pessoa@teste.com","a".repeat(73)).isEmpty());
        verifyNoInteractions(repo);
    }
    @Test void loginInexistenteRetornaVazio() {
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.empty());
        assertTrue(service.autenticar("pessoa@teste.com","SenhaSegura123").isEmpty());
    }
    @Test void loginBloqueiaPerfisAntigos() {
        Usuario u=cliente(true);u.setCargo("VENDEDOR");
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.of(u));
        assertTrue(service.autenticar("pessoa@teste.com","SenhaSegura123").isEmpty());
    }
    @Test void loginBloqueiaSenhaAusente() {
        Usuario u=cliente(true);u.setSenha(null);
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.of(u));
        assertTrue(service.autenticar("pessoa@teste.com","SenhaSegura123").isEmpty());
    }
    @Test void loginComSenhaErradaNaoEmiteEvento() {
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.of(cliente(true)));
        when(encoder.matches("errada","hash")).thenReturn(false);
        assertTrue(service.autenticar("pessoa@teste.com","errada").isEmpty());
        verifyNoInteractions(auditoria);
    }
    @Test void loginBemSucedidoMantemOperacaoSeAuditoriaFalhar() {
        when(repo.findByLogin("pessoa@teste.com")).thenReturn(Optional.of(cliente(true)));
        when(encoder.matches("SenhaSegura123","hash")).thenReturn(true);
        doThrow(new RuntimeException("auditoria fora do ar")).when(auditoria).enviar(any(LogOperacaoDTO.class));
        assertTrue(service.autenticar("pessoa@teste.com","SenhaSegura123").isPresent());
    }
}
