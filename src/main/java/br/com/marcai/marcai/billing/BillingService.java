package br.com.marcai.marcai.billing;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.config.AppProperties;
import br.com.marcai.marcai.tenant.SubscriptionStatus;
import br.com.marcai.marcai.tenant.Tenant;
import br.com.marcai.marcai.tenant.TenantRepository;
import br.com.marcai.marcai.tenant.TenantService;
import br.com.marcai.marcai.user.AppUser;
import br.com.marcai.marcai.user.UserRepository;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cobrança da assinatura do Marcai via Stripe Checkout (o cartão é digitado na página do
 * Stripe, nunca no nosso servidor - isso reduz muito a responsabilidade com dados de cartão).
 */
@Service
public class BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingService.class);
    private static final long WEBHOOK_TOLERANCE_SECONDS = 300;

    private final AppProperties props;
    private final TenantService tenants;
    private final TenantRepository tenantRepo;
    private final UserRepository users;
    private final JsonMapper json;
    private final RestClient stripe = RestClient.builder().baseUrl("https://api.stripe.com/v1").build();

    public BillingService(AppProperties props, TenantService tenants, TenantRepository tenantRepo,
                          UserRepository users, JsonMapper json) {
        this.props = props;
        this.tenants = tenants;
        this.tenantRepo = tenantRepo;
        this.users = users;
        this.json = json;
    }

    /** Cria a sessão de pagamento e devolve a URL para onde o front redireciona o dono. */
    public String createCheckoutUrl(UUID tenantId, UUID userId) {
        String key = props.stripe().secretKey();
        String priceId = props.stripe().priceId();
        if (key == null || key.isBlank() || priceId == null || priceId.isBlank()) {
            throw ApiException.unavailable("Pagamentos ainda não configurados");
        }
        Tenant tenant = tenants.get(tenantId);
        AppUser owner = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("Usuário inexistente"));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "subscription");
        form.add("line_items[0][price]", priceId);
        form.add("line_items[0][quantity]", "1");
        form.add("success_url", props.baseUrl() + "/billing/success");
        form.add("cancel_url", props.baseUrl() + "/billing/cancel");
        form.add("client_reference_id", tenantId.toString());
        form.add("subscription_data[metadata][tenant_id]", tenantId.toString());
        if (tenant.getStripeCustomerId() != null) {
            form.add("customer", tenant.getStripeCustomerId());
        } else {
            form.add("customer_email", owner.getEmail());
        }

        try {
            Map<String, Object> session = stripe.post()
                    .uri("/checkout/sessions")
                    .header("Authorization", "Bearer " + key)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});
            Object url = session == null ? null : session.get("url");
            if (url == null) throw ApiException.unavailable("Não foi possível iniciar o pagamento");
            return url.toString();
        } catch (RestClientException e) {
            log.error("Falha ao criar sessão no Stripe", e);
            throw ApiException.unavailable("Não foi possível iniciar o pagamento");
        }
    }

    /** Processa um evento enviado pelo Stripe. A assinatura é validada ANTES de qualquer coisa. */
    @Transactional
    @SuppressWarnings("unchecked")
    public void handleWebhook(String payload, String signatureHeader) {
        String secret = props.stripe().webhookSecret();
        if (secret == null || secret.isBlank()) {
            throw ApiException.unavailable("Webhook não configurado");
        }
        if (!StripeSignature.verify(payload, signatureHeader, secret, WEBHOOK_TOLERANCE_SECONDS, Instant.now())) {
            throw ApiException.badRequest("Assinatura inválida");
        }

        Map<String, Object> event = json.readValue(payload, Map.class);
        String type = String.valueOf(event.get("type"));
        Map<String, Object> data = (Map<String, Object>) event.get("data");
        Map<String, Object> object = data == null ? Map.of() : (Map<String, Object>) data.get("object");
        String customerId = object.get("customer") == null ? null : object.get("customer").toString();

        switch (type) {
            case "checkout.session.completed" -> {
                Object ref = object.get("client_reference_id");
                if (ref != null && customerId != null) {
                    tenantRepo.findById(UUID.fromString(ref.toString())).ifPresent(t -> {
                        t.setStripeCustomerId(customerId);
                        t.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
                    });
                }
            }
            case "customer.subscription.updated", "customer.subscription.deleted" -> {
                String status = String.valueOf(object.get("status"));
                updateByCustomer(customerId, mapStatus(status));
            }
            case "invoice.payment_failed" -> updateByCustomer(customerId, SubscriptionStatus.PAST_DUE);
            default -> log.debug("Evento Stripe ignorado: {}", type);
        }
    }

    private void updateByCustomer(String customerId, SubscriptionStatus status) {
        if (customerId == null) return;
        tenantRepo.findByStripeCustomerId(customerId).ifPresent(t -> t.setSubscriptionStatus(status));
    }

    private static SubscriptionStatus mapStatus(String stripeStatus) {
        return switch (stripeStatus) {
            case "active", "trialing" -> SubscriptionStatus.ACTIVE;
            case "past_due", "unpaid", "incomplete" -> SubscriptionStatus.PAST_DUE;
            default -> SubscriptionStatus.CANCELED;
        };
    }
}
