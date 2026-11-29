package br.com.marcai.marcai.professional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {
    List<Professional> findByTenantIdOrderByName(UUID tenantId);
    List<Professional> findByTenantIdAndActiveTrueOrderByName(UUID tenantId);
    Optional<Professional> findByIdAndTenantId(UUID id, UUID tenantId);
    long countByTenantIdAndActiveTrue(UUID tenantId);
}
