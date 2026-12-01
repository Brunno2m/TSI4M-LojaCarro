package br.org.edu.ifrn.LojaCarro.dto;

import java.time.LocalDateTime;

public record DisponibilidadeResponse(
        Long carroId,
        LocalDateTime inicio,
        LocalDateTime fim,
        boolean disponivel,
        String motivo
) {}
