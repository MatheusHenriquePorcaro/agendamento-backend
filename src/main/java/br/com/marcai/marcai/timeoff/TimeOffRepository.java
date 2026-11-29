package br.com.marcai.marcai.timeoff;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimeOffRepository extends JpaRepository<TimeOff, UUID> {

    List<TimeOff> findByTenantIdAndDateToGreaterThanEqualOrderByDateFrom(UUID tenantId, LocalDate from);

    Optional<TimeOff> findByIdAndTenantId(UUID id, UUID tenantId);

    /** Quantas folgas cobrem esse dia para esse profissional (ou para o estabelecimento todo). */
    @Query("""
           select count(t) from TimeOff t
           where t.tenantId = :tenantId
             and (t.professionalId is null or t.professionalId = :professionalId)
             and t.dateFrom <= :date and t.dateTo >= :date
           """)
    long countCovering(@Param("tenantId") UUID tenantId,
                       @Param("professionalId") UUID professionalId,
                       @Param("date") LocalDate date);
}
