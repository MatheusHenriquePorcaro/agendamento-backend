package br.com.marcai.marcai.appointment;

import br.com.marcai.marcai.catalog.ServiceItem;
import br.com.marcai.marcai.catalog.ServiceItemRepository;
import br.com.marcai.marcai.catalog.ServiceResponse;
import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.professional.Professional;
import br.com.marcai.marcai.professional.ProfessionalRepository;
import br.com.marcai.marcai.tenant.Tenant;
import br.com.marcai.marcai.tenant.TenantService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Página pública de agendamento: o cliente final NÃO precisa de login. */
@RestController
@RequestMapping("/api/public/{slug}")
public class PublicBookingController {

    public record PublicTenantResponse(String name, String slug, String timezone,
                                       LocalTime openingTime, LocalTime closingTime, List<Integer> workingDays) {}

    public record PublicProfessional(UUID id, String name) {}

    public record AvailabilityResponse(LocalDate date, String timezone, List<Instant> slots) {}

    /** Resposta mínima: não devolve dados de outros clientes. */
    public record BookingConfirmation(UUID id, Instant startsAt, Instant endsAt, String professionalName) {}

    private final TenantService tenants;
    private final ServiceItemRepository services;
    private final ProfessionalRepository professionals;
    private final AvailabilityService availability;
    private final AppointmentService appointments;

    public PublicBookingController(TenantService tenants, ServiceItemRepository services,
                                   ProfessionalRepository professionals, AvailabilityService availability,
                                   AppointmentService appointments) {
        this.tenants = tenants;
        this.services = services;
        this.professionals = professionals;
        this.availability = availability;
        this.appointments = appointments;
    }

    @GetMapping
    public PublicTenantResponse info(@PathVariable String slug) {
        Tenant t = tenants.bySlug(slug);
        List<Integer> days = Arrays.stream(t.getWorkingDays().split(",")).map(Integer::parseInt).toList();
        return new PublicTenantResponse(t.getName(), t.getSlug(), t.getTimezone(),
                t.getOpeningTime(), t.getClosingTime(), days);
    }

    @GetMapping("/services")
    public List<ServiceResponse> services(@PathVariable String slug) {
        Tenant t = tenants.requireOperational(tenants.bySlug(slug));
        return services.findByTenantIdAndActiveTrueOrderByName(t.getId())
                .stream().map(ServiceResponse::from).toList();
    }

    @GetMapping("/professionals")
    public List<PublicProfessional> professionals(@PathVariable String slug) {
        Tenant t = tenants.requireOperational(tenants.bySlug(slug));
        return professionals.findByTenantIdAndActiveTrueOrderByName(t.getId())
                .stream().map(p -> new PublicProfessional(p.getId(), p.getName())).toList();
    }

    @GetMapping("/availability")
    public AvailabilityResponse availability(
            @PathVariable String slug,
            @RequestParam UUID serviceId,
            @RequestParam(required = false) UUID professionalId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Tenant t = tenants.requireOperational(tenants.bySlug(slug));
        ServiceItem s = services.findByIdAndTenantId(serviceId, t.getId())
                .filter(ServiceItem::isActive)
                .orElseThrow(() -> ApiException.notFound("Serviço não encontrado"));

        List<Professional> active = professionals.findByTenantIdAndActiveTrueOrderByName(t.getId());
        if (professionalId != null) {
            active = active.stream().filter(p -> p.getId().equals(professionalId)).toList();
            if (active.isEmpty()) throw ApiException.notFound("Profissional não encontrado");
        }
        return new AvailabilityResponse(date, t.getTimezone(), availability.freeSlotsAny(t, active, s, date));
    }

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingConfirmation book(@PathVariable String slug, @Valid @RequestBody BookingRequest request) {
        Appointment a = appointments.book(tenants.bySlug(slug), request);
        String professionalName = professionals.findById(a.getProfessionalId()).map(Professional::getName).orElse(null);
        return new BookingConfirmation(a.getId(), a.getStartsAt(), a.getEndsAt(), professionalName);
    }
}
