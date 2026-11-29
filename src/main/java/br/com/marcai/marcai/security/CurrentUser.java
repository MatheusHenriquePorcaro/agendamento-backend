package br.com.marcai.marcai.security;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/** Dados do usuário logado, lidos do token JWT já validado. */
public record CurrentUser(UUID id, UUID tenantId, String role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                UUID.fromString(jwt.getClaimAsString("tenant")),
                jwt.getClaimAsString("role"));
    }
}
