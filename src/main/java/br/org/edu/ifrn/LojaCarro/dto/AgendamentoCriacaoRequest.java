package br.org.edu.ifrn.LojaCarro.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDateTime;

public record AgendamentoCriacaoRequest(
        @NotNull @Positive Long carroId,
        @NotNull @Future LocalDateTime inicio
) {}
