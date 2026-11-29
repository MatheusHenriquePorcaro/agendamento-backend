package br.com.marcai.marcai.tenant;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Expediente do estabelecimento (só o dono altera). */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    public record SettingsRequest(
            @NotBlank String timezone,
            @NotNull LocalTime openingTime,
            @NotNull LocalTime closingTime,
            @NotEmpty List<@Min(1) @Max(7) Integer> workingDays) {}

    public record SettingsResponse(String timezone, LocalTime openingTime, LocalTime closingTime,
                                   List<Integer> workingDays) {}

    private final TenantService tenants;

    public SettingsController(TenantService tenants) {
        this.tenants = tenants;
    }

    @GetMapping
    public SettingsResponse get(@AuthenticationPrincipal Jwt jwt) {
        return toResponse(tenants.get(CurrentUser.from(jwt).tenantId()));
    }

    @PutMapping
    @Transactional
    public SettingsResponse update(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SettingsRequest r) {
        Tenant t = tenants.get(CurrentUser.from(jwt).tenantId());
        try {
            ZoneId.of(r.timezone());
        } catch (DateTimeException e) {
            throw ApiException.badRequest("Fuso horário inválido");
        }
        if (!r.closingTime().isAfter(r.openingTime())) {
            throw ApiException.badRequest("O fechamento deve ser depois da abertura");
        }
        String days = r.workingDays().stream().distinct().sorted()
                .map(String::valueOf).collect(Collectors.joining(","));
        t.updateSettings(r.timezone(), r.openingTime(), r.closingTime(), days);
        return toResponse(t);
    }

    private SettingsResponse toResponse(Tenant t) {
        List<Integer> days = Arrays.stream(t.getWorkingDays().split(",")).map(Integer::parseInt).toList();
        return new SettingsResponse(t.getTimezone(), t.getOpeningTime(), t.getClosingTime(), days);
    }
}
