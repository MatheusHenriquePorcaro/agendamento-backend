package br.com.marcai.marcai.auth;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.security.JwtService;
import br.com.marcai.marcai.tenant.Tenant;
import br.com.marcai.marcai.tenant.TenantRepository;
import br.com.marcai.marcai.user.AppUser;
import br.com.marcai.marcai.user.Role;
import br.com.marcai.marcai.user.UserRepository;
import br.com.marcai.marcai.config.AppProperties;
import br.com.marcai.marcai.mail.EmailTemplates;
import br.com.marcai.marcai.mail.OutgoingEmails;
import br.com.marcai.marcai.professional.Professional;
import br.com.marcai.marcai.professional.ProfessionalRepository;
import java.text.Normalizer;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final int TRIAL_DAYS = 14;

    private final TenantRepository tenants;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ProfessionalRepository professionals;
    private final PasswordResetTokenRepository resetTokens;
    private final ApplicationEventPublisher events;
    private final AppProperties props;
    /** Hash falso usado para gastar o mesmo tempo quando o e-mail não existe (evita descobrir e-mails pelo tempo de resposta). */
    private final String dummyHash;

    public AuthService(TenantRepository tenants, UserRepository users, PasswordEncoder encoder, JwtService jwt,
                       ProfessionalRepository professionals, PasswordResetTokenRepository resetTokens,
                       ApplicationEventPublisher events, AppProperties props) {
        this.professionals = professionals;
        this.resetTokens = resetTokens;
        this.events = events;
        this.props = props;
        this.tenants = tenants;
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.dummyHash = encoder.encode("senha-falsa-para-timing");
    }

    @Transactional
    public TokenResponse register(RegisterRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("E-mail já cadastrado");
        }
        Tenant tenant = tenants.save(new Tenant(
                r.businessName().trim(),
                uniqueSlug(r.businessName()),
                Instant.now().plus(TRIAL_DAYS, ChronoUnit.DAYS)));
        AppUser owner = users.save(new AppUser(
                tenant.getId(), r.name().trim(), email, encoder.encode(r.password()), Role.OWNER));
        // todo estabelecimento começa com 1 profissional: o próprio dono
        professionals.save(new Professional(tenant.getId(), r.name().trim()));
        return token(owner);
    }

    /** Sempre responde igual, exista o e-mail ou não (não revela quem tem conta). */
    @Transactional
    public void forgotPassword(String rawEmail) {
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);
        users.findByEmail(email).ifPresent(user -> {
            String token = TokenHasher.newToken();
            resetTokens.save(new PasswordResetToken(
                    user.getId(), TokenHasher.sha256(token), Instant.now().plus(60, ChronoUnit.MINUTES)));
            String link = props.baseUrl() + "/reset-password?token=" + token;
            events.publishEvent(new OutgoingEmails(List.of(
                    EmailTemplates.passwordReset(user.getEmail(), user.getName(), link))));
        });
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken t = resetTokens.findByTokenHash(TokenHasher.sha256(token))
                .filter(x -> x.isUsable(Instant.now()))
                .orElseThrow(() -> ApiException.badRequest("Link inválido ou expirado"));
        AppUser user = users.findById(t.getUserId())
                .orElseThrow(() -> ApiException.badRequest("Link inválido ou expirado"));
        user.setPasswordHash(encoder.encode(newPassword));
        t.markUsed(Instant.now());
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest r) {
        String email = r.email().trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByEmail(email).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyHash;
        boolean ok = encoder.matches(r.password(), hash);
        if (user == null || !ok) {
            throw ApiException.unauthorized("Credenciais inválidas");
        }
        return token(user);
    }

    private TokenResponse token(AppUser user) {
        return new TokenResponse(jwt.issue(user), "Bearer", jwt.ttlSeconds());
    }

    private String uniqueSlug(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (base.length() > 40) base = base.substring(0, 40).replaceAll("-+$", "");
        if (base.isBlank()) base = "negocio";
        String slug = base;
        while (tenants.existsBySlug(slug)) {
            slug = base + "-" + ThreadLocalRandom.current().nextInt(1000, 10000);
        }
        return slug;
    }
}
