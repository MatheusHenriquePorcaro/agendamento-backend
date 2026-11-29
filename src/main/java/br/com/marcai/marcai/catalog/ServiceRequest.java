package br.com.marcai.marcai.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ServiceRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 500) String description,
        @Min(5) @Max(480) int durationMinutes,
        @Min(0) int priceCents,
        Boolean active) {}
