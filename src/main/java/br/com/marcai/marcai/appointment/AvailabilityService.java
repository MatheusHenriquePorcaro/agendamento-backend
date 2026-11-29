package br.com.marcai.marcai.appointment;

import br.com.marcai.marcai.catalog.ServiceItem;
import br.com.marcai.marcai.professional.Professional;
import br.com.marcai.marcai.tenant.Tenant;
import br.com.marcai.marcai.timeoff.TimeOffRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AvailabilityService {

    static final int STEP_MINUTES = 30;

    private final AppointmentRepository appointments;
    private final TimeOffRepository timeOff;

    public AvailabilityService(AppointmentRepository appointments, TimeOffRepository timeOff) {
        this.appointments = appointments;
        this.timeOff = timeOff;
    }

    /** Horários livres de UM profissional em um dia. */
    @Transactional(readOnly = true)
    public List<Instant> freeSlots(Tenant tenant, Professional professional, ServiceItem service, LocalDate date) {
        if (!tenant.worksOn(date.getDayOfWeek())) return List.of();                       // dia de folga semanal
        if (timeOff.countCovering(tenant.getId(), professional.getId(), date) > 0) return List.of(); // feriado/folga

        ZoneId zone = ZoneId.of(tenant.getTimezone());
        Instant open = date.atTime(tenant.getOpeningTime()).atZone(zone).toInstant();
        Instant close = date.atTime(tenant.getClosingTime()).atZone(zone).toInstant();

        List<SlotCalculator.Interval> busy = appointments
                .findBusy(professional.getId(), open, close, AppointmentStatus.SCHEDULED).stream()
                .map(a -> new SlotCalculator.Interval(a.getStartsAt(), a.getEndsAt()))
                .toList();

        return SlotCalculator.freeSlots(open, close, service.getDurationMinutes(), STEP_MINUTES, busy, Instant.now());
    }

    /** Horários em que PELO MENOS UM dos profissionais está livre ("qualquer profissional"). */
    @Transactional(readOnly = true)
    public List<Instant> freeSlotsAny(Tenant tenant, List<Professional> professionals, ServiceItem service, LocalDate date) {
        TreeSet<Instant> union = new TreeSet<>();
        for (Professional p : professionals) {
            union.addAll(freeSlots(tenant, p, service, date));
        }
        return new ArrayList<>(union);
    }
}
