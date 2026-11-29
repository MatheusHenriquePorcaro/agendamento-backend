package br.com.marcai.marcai.billing;

import br.com.marcai.marcai.security.CurrentUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/billing")
public class BillingController {

    public record CheckoutResponse(String url) {}

    private final BillingService billing;

    public BillingController(BillingService billing) {
        this.billing = billing;
    }

    /** Só o OWNER chega aqui (regra no SecurityConfig). */
    @PostMapping("/checkout")
    public CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt) {
        CurrentUser cu = CurrentUser.from(jwt);
        return new CheckoutResponse(billing.createCheckoutUrl(cu.tenantId(), cu.id()));
    }

    /** Chamado pelo Stripe (não pelo nosso front). O corpo precisa chegar CRU para a assinatura bater. */
    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody String payload,
                                        @RequestHeader(value = "Stripe-Signature", required = false) String signature) {
        billing.handleWebhook(payload, signature);
        return ResponseEntity.ok().build();
    }
}
