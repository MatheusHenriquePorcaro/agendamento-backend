package br.com.marcai.marcai.appointment;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/** professionalId é opcional: vazio = "qualquer profissional livre". */
public record BookingRequest(
        @NotNull UUID serviceId,
        UUID professionalId,
        @NotNull Instant startsAt,
        @NotBlank @Size(max = 120) String customerName,
        @NotBlank @Email @Size(max = 160) String customerEmail,
        @Size(max = 30) String customerPhone) {}
