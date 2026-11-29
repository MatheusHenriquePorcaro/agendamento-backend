package br.com.marcai.marcai.professional;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.tenant.TenantService;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProfessionalService {

    private final ProfessionalRepository repo;
    private final TenantService tenants;

    public ProfessionalService(ProfessionalRepository repo, TenantService tenants) {
        this.repo = repo;
        this.tenants = tenants;
    }

    @Transactional(readOnly = true)
    public List<ProfessionalResponse> list(UUID tenantId) {
        return repo.findByTenantIdOrderByName(tenantId).stream().map(ProfessionalResponse::from).toList();
    }

    public ProfessionalResponse create(UUID tenantId, ProfessionalRequest r) {
        tenants.requireOperational(tenants.get(tenantId));
        return ProfessionalResponse.from(repo.save(new Professional(tenantId, r.name().trim())));
    }

    public ProfessionalResponse update(UUID tenantId, UUID id, ProfessionalRequest r) {
        Professional p = find(tenantId, id);
        boolean active = r.active() == null || r.active();
        if (!active && p.isActive() && repo.countByTenantIdAndActiveTrue(tenantId) <= 1) {
            throw ApiException.conflict("Mantenha pelo menos um profissional ativo");
        }
        p.update(r.name().trim(), active);
        return ProfessionalResponse.from(p);
    }

    private Professional find(UUID tenantId, UUID id) {
        return repo.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Profissional não encontrado"));
    }
}
