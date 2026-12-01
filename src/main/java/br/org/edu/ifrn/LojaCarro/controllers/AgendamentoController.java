package br.org.edu.ifrn.LojaCarro.controllers;

import br.org.edu.ifrn.LojaCarro.dto.AgendamentoCriacaoRequest;
import br.org.edu.ifrn.LojaCarro.dto.AgendamentoResponse;
import br.org.edu.ifrn.LojaCarro.dto.DisponibilidadeResponse;
import br.org.edu.ifrn.LojaCarro.services.AgendamentoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/agendamentos")
public class AgendamentoController {

    private final AgendamentoService service;

    public AgendamentoController(AgendamentoService service) {
        this.service = service;
    }

    // Consulta publica. O backend verifica novamente no POST, sob lock.
    @GetMapping("/disponibilidade")
    public DisponibilidadeResponse disponibilidade(
            @RequestParam Long carroId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio) {
        return service.consultarDisponibilidade(carroId, inicio);
    }

    @PostMapping
    public ResponseEntity<AgendamentoResponse> agendar(
            @Valid @RequestBody AgendamentoCriacaoRequest dados,
            @AuthenticationPrincipal Jwt jwt) {
        AgendamentoResponse salvo = service.agendar(id(jwt), dados);
        return ResponseEntity.created(URI.create("/api/agendamentos/" + salvo.id())).body(salvo);
    }

    @GetMapping("/meus")
    public List<AgendamentoResponse> meus(@AuthenticationPrincipal Jwt jwt) {
        return service.listarMeus(id(jwt));
    }

    @GetMapping("/admin")
    public List<AgendamentoResponse> listarAdmin(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long carroId) {
        return service.listarAdministrativo(data, carroId);
    }

    @GetMapping("/{id}")
    public AgendamentoResponse buscar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.buscar(id, id(jwt), admin(jwt));
    }

    @PatchMapping("/{id}/cancelar")
    public AgendamentoResponse cancelar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.cancelar(id, id(jwt), jwt.getClaimAsString("nome"), admin(jwt));
    }

    @PatchMapping("/{id}/iniciar")
    public AgendamentoResponse iniciar(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.iniciar(id, id(jwt), jwt.getClaimAsString("nome"));
    }

    @PatchMapping("/{id}/concluir")
    public AgendamentoResponse concluir(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.concluir(id, id(jwt), jwt.getClaimAsString("nome"));
    }

    private Long id(Jwt jwt) {
        if (jwt == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token ausente.");
        }
        try {
            long id = Long.parseLong(jwt.getSubject());
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token invalido.");
        }
    }

    private boolean admin(Jwt jwt) {
        return "ADMIN".equals(jwt.getClaimAsString("perfil"));
    }
}
