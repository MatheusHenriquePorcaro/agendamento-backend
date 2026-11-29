package br.com.marcai.marcai.appointment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    List<Appointment> findByTenantIdAndStartsAtBetweenOrderByStartsAt(UUID tenantId, Instant from, Instant to);

    Optional<Appointment> findByIdAndTenantId(UUID id, UUID tenantId);

    /** Agendamentos ativos DE UM PROFISSIONAL que encostam na janela [start, end]. */
    @Query("""
           select a from Appointment a
           where a.professionalId = :professionalId
             and a.status = :status
             and a.startsAt < :end
             and a.endsAt > :start
           """)
    List<Appointment> findBusy(@Param("professionalId") UUID professionalId,
                               @Param("start") Instant start,
                               @Param("end") Instant end,
                               @Param("status") AppointmentStatus status);
}
