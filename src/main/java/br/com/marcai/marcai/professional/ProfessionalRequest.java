package br.com.marcai.marcai.professional;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfessionalRequest(@NotBlank @Size(max = 120) String name, Boolean active) {}
