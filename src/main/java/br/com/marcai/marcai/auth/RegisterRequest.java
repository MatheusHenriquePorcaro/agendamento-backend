package br.com.marcai.marcai.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String businessName,
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Email @Size(max = 160) String email,
        // bcrypt só considera os 72 primeiros bytes, por isso o máximo
        @NotBlank @Size(min = 10, max = 72) String password) {}
