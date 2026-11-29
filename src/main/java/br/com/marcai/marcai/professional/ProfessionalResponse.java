package br.com.marcai.marcai.professional;

import java.util.UUID;

public record ProfessionalResponse(UUID id, String name, boolean active) {
    public static ProfessionalResponse from(Professional p) {
        return new ProfessionalResponse(p.getId(), p.getName(), p.isActive());
    }
}
