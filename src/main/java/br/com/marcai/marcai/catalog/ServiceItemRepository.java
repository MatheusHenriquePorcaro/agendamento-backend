package br.com.marcai.marcai.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceItemRepository extends JpaRepository<ServiceItem, UUID> {
    List<ServiceItem> findByTenantIdOrderByName(UUID tenantId);
    List<ServiceItem> findByTenantIdAndActiveTrueOrderByName(UUID tenantId);
    Optional<ServiceItem> findByIdAndTenantId(UUID id, UUID tenantId);
}
