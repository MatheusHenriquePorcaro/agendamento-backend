package br.com.marcai.marcai.timeoff;

import java.time.LocalDate;
import java.util.UUID;

public record TimeOffResponse(UUID id, UUID professionalId, LocalDate dateFrom, LocalDate dateTo, String reason) {
    public static TimeOffResponse from(TimeOff t) {
        return new TimeOffResponse(t.getId(), t.getProfessionalId(), t.getDateFrom(), t.getDateTo(), t.getReason());
    }
}
