package br.com.marcai.marcai.tenant;

import br.com.marcai.marcai.security.CurrentUser;
import br.com.marcai.marcai.user.AppUser;
import br.com.marcai.marcai.user.UserRepository;
import br.com.marcai.marcai.common.ApiException;
import java.time.Instant;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Quem sou eu?" - o front usa para montar o painel logo após o login. */
@RestController
@RequestMapping("/api/me")
public class MeController {

    public record MeResponse(String userName, String email, String role,
                             String businessName, String slug, String timezone,
                             SubscriptionStatus subscriptionStatus, Instant trialEndsAt) {}

    private final UserRepository users;
    private final TenantService tenants;

    public MeController(UserRepository users, TenantService tenants) {
        this.users = users;
        this.tenants = tenants;
    }

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        CurrentUser cu = CurrentUser.from(jwt);
        AppUser u = users.findById(cu.id()).orElseThrow(() -> ApiException.unauthorized("Usuário inexistente"));
        Tenant t = tenants.get(cu.tenantId());
        return new MeResponse(u.getName(), u.getEmail(), u.getRole().name(),
                t.getName(), t.getSlug(), t.getTimezone(), t.getSubscriptionStatus(), t.getTrialEndsAt());
    }
}
