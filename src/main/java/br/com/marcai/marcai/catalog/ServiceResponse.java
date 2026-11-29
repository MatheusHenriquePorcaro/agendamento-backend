package br.com.marcai.marcai.catalog;

import java.util.UUID;

public record ServiceResponse(UUID id, String name, String description,
                              int durationMinutes, int priceCents, boolean active) {

    public static ServiceResponse from(ServiceItem s) {
        return new ServiceResponse(s.getId(), s.getName(), s.getDescription(),
                s.getDurationMinutes(), s.getPriceCents(), s.isActive());
    }
}
