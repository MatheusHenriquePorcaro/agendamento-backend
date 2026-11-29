package br.com.marcai.marcai.tenant;

import br.com.marcai.marcai.common.ApiException;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TenantService {

    private final TenantRepository repo;

    public TenantService(TenantRepository repo) {
        this.repo = repo;
    }

    public Tenant get(UUID id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Estabelecimento não encontrado"));
    }

    public Tenant bySlug(String slug) {
        return repo.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Estabelecimento não encontrado"));
    }

    /** Bloqueia o uso quando o teste grátis acabou ou a assinatura não está paga. */
    public Tenant requireOperational(Tenant tenant) {
        if (!tenant.isOperational(Instant.now())) {
            throw ApiException.paymentRequired("Assinatura inativa. Regularize o pagamento para continuar.");
        }
        return tenant;
    }
}
