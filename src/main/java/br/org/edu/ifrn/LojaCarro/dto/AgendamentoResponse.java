package br.org.edu.ifrn.LojaCarro.dto;

import java.time.LocalDateTime;

public record AgendamentoResponse(
        Long id,
        Long usuarioId,
        String clienteNome,
        Long carroId,
        String marca,
        String modelo,
        LocalDateTime inicio,
        LocalDateTime fim,
        String status,
        LocalDateTime canceladoEm
) {}
