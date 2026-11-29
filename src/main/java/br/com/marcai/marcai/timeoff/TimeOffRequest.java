package br.com.marcai.marcai.timeoff;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public record TimeOffRequest(UUID professionalId, @NotNull LocalDate dateFrom,
                             @NotNull LocalDate dateTo, @Size(max = 160) String reason) {}
