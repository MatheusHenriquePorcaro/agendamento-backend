package br.com.marcai.marcai.appointment;

import java.time.Instant;
import java.util.UUID;

public record AppointmentResponse(UUID id, UUID serviceId, UUID professionalId, String customerName,
                                  String customerEmail, String customerPhone, Instant startsAt,
                                  Instant endsAt, AppointmentStatus status) {

    public static AppointmentResponse from(Appointment a) {
        return new AppointmentResponse(a.getId(), a.getServiceId(), a.getProfessionalId(), a.getCustomerName(),
                a.getCustomerEmail(), a.getCustomerPhone(), a.getStartsAt(), a.getEndsAt(), a.getStatus());
    }
}
