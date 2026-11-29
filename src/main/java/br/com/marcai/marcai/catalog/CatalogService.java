package br.com.marcai.marcai.catalog;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.tenant.TenantService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras do cadastro de serviços. Todo acesso é filtrado pelo tenant do usuário logado. */
@Service
@Transactional
public class CatalogService {

    private final ServiceItemRepository repo;
    private final TenantService tenants;

    public CatalogService(ServiceItemRepository repo, TenantService tenants) {
        this.repo = repo;
        this.tenants = tenants;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> list(UUID tenantId) {
        return repo.findByTenantIdOrderByName(tenantId).stream().map(ServiceResponse::from).toList();
    }

    public ServiceResponse create(UUID tenantId, ServiceRequest r) {
        tenants.requireOperational(tenants.get(tenantId));
        ServiceItem s = new ServiceItem(tenantId, r.name().trim(), r.description(), r.durationMinutes(), r.priceCents());
        return ServiceResponse.from(repo.save(s));
    }

    public ServiceResponse update(UUID tenantId, UUID id, ServiceRequest r) {
        ServiceItem s = find(tenantId, id);
        s.update(r.name().trim(), r.description(), r.durationMinutes(), r.priceCents(),
                r.active() == null || r.active());
        return ServiceResponse.from(s);
    }

    /** Não apaga de verdade: agendamentos antigos continuam apontando para o serviço. */
    public void deactivate(UUID tenantId, UUID id) {
        find(tenantId, id).deactivate();
    }

    private ServiceItem find(UUID tenantId, UUID id) {
        return repo.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Serviço não encontrado"));
    }
}
