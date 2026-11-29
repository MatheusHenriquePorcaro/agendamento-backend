package br.com.marcai.marcai.appointment;

import br.com.marcai.marcai.catalog.ServiceItem;
import br.com.marcai.marcai.catalog.ServiceItemRepository;
import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.mail.EmailMessage;
import br.com.marcai.marcai.mail.EmailTemplates;
import br.com.marcai.marcai.mail.OutgoingEmails;
import br.com.marcai.marcai.professional.Professional;
import br.com.marcai.marcai.professional.ProfessionalRepository;
import br.com.marcai.marcai.tenant.Tenant;
import br.com.marcai.marcai.tenant.TenantService;
import br.com.marcai.marcai.user.Role;
import br.com.marcai.marcai.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AppointmentService {

    private static final long MAX_RANGE_DAYS = 62;
    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final AppointmentRepository appointments;
    private final ServiceItemRepository services;
    private final ProfessionalRepository professionals;
    private final AvailabilityService availability;
    private final TenantService tenants;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public AppointmentService(AppointmentRepository appointments, ServiceItemRepository services,
                              ProfessionalRepository professionals, AvailabilityService availability,
                              TenantService tenants, UserRepository users, ApplicationEventPublisher events) {
        this.appointments = appointments;
        this.services = services;
        this.professionals = professionals;
        this.availability = availability;
        this.tenants = tenants;
        this.users = users;
        this.events = events;
    }

    /** Cria um agendamento (página pública do cliente final). */
    public Appointment book(Tenant tenant, BookingRequest r) {
        tenants.requireOperational(tenant);

        ServiceItem service = services.findByIdAndTenantId(r.serviceId(), tenant.getId())
                .filter(ServiceItem::isActive)
                .orElseThrow(() -> ApiException.notFound("Serviço não encontrado"));

        List<Professional> candidates = professionals.findByTenantIdAndActiveTrueOrderByName(tenant.getId());
        if (r.professionalId() != null) {
            candidates = candidates.stream().filter(p -> p.getId().equals(r.professionalId())).toList();
        }
        if (candidates.isEmpty()) throw ApiException.notFound("Profissional não encontrado");

        // O horário pedido precisa estar entre os livres calculados pelo servidor
        // (assim ninguém agenda fora do expediente, em folga ou no passado).
        ZoneId zone = ZoneId.of(tenant.getTimezone());
        LocalDate date = r.startsAt().atZone(zone).toLocalDate();
        Professional chosen = null;
        for (Professional p : candidates) {
            if (availability.freeSlots(tenant, p, service, date).contains(r.startsAt())) {
                chosen = p;
                break;
            }
        }
        if (chosen == null) throw ApiException.conflict("Horário indisponível");
        final Professional pro = chosen; // cópia "final" para poder usar dentro de lambdas

        Appointment appointment = new Appointment(
                tenant.getId(), pro.getId(), service.getId(),
                r.customerName().trim(), r.customerEmail().trim().toLowerCase(Locale.ROOT),
                r.customerPhone(), r.startsAt(), r.startsAt().plus(Duration.ofMinutes(service.getDurationMinutes())));
        Appointment saved;
        try {
            // saveAndFlush força o INSERT agora: se dois clientes pegarem o mesmo horário
            // ao mesmo tempo, o banco (constraint no_overlap_professional) rejeita um deles.
            saved = appointments.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("Horário indisponível");
        }

        String when = format(saved.getStartsAt(), zone);
        List<EmailMessage> mails = new ArrayList<>();
        mails.add(EmailTemplates.bookingForCustomer(saved.getCustomerEmail(), saved.getCustomerName(),
                tenant.getName(), service.getName(), pro.getName(), when));
        users.findByTenantIdAndRole(tenant.getId(), Role.OWNER).forEach(o ->
                mails.add(EmailTemplates.bookingForOwner(o.getEmail(), saved.getCustomerName(),
                        saved.getCustomerEmail(), saved.getCustomerPhone(), service.getName(), pro.getName(), when)));
        events.publishEvent(new OutgoingEmails(mails)); // enviado só após o commit
        return saved;
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> list(UUID tenantId, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw ApiException.badRequest("Período inválido (máximo de " + MAX_RANGE_DAYS + " dias)");
        }
        ZoneId zone = ZoneId.of(tenants.get(tenantId).getTimezone());
        return appointments.findByTenantIdAndStartsAtBetweenOrderByStartsAt(
                        tenantId,
                        from.atStartOfDay(zone).toInstant(),
                        to.plusDays(1).atStartOfDay(zone).toInstant())
                .stream().map(AppointmentResponse::from).toList();
    }

    public AppointmentResponse cancel(UUID tenantId, UUID id) {
        Appointment a = appointments.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Agendamento não encontrado"));
        boolean wasScheduled = a.getStatus() == AppointmentStatus.SCHEDULED;
        a.cancel();
        if (wasScheduled) {
            Tenant tenant = tenants.get(tenantId);
            events.publishEvent(new OutgoingEmails(List.of(EmailTemplates.cancelledForCustomer(
                    a.getCustomerEmail(), a.getCustomerName(), tenant.getName(),
                    format(a.getStartsAt(), ZoneId.of(tenant.getTimezone()))))));
        }
        return AppointmentResponse.from(a);
    }

    private static String format(Instant instant, ZoneId zone) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", PT_BR).format(instant.atZone(zone));
    }
}
