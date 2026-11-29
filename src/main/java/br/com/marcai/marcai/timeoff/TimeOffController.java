package br.com.marcai.marcai.timeoff;

import br.com.marcai.marcai.common.ApiException;
import br.com.marcai.marcai.professional.ProfessionalRepository;
import br.com.marcai.marcai.security.CurrentUser;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Folgas e feriados (só o dono). Folgas novas não cancelam agendamentos já marcados. */
@RestController
@RequestMapping("/api/time-off")
@Transactional
public class TimeOffController {

    private final TimeOffRepository repo;
    private final ProfessionalRepository professionals;

    public TimeOffController(TimeOffRepository repo, ProfessionalRepository professionals) {
        this.repo = repo;
        this.professionals = professionals;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<TimeOffResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return repo.findByTenantIdAndDateToGreaterThanEqualOrderByDateFrom(
                        CurrentUser.from(jwt).tenantId(), LocalDate.now().minusDays(1))
                .stream().map(TimeOffResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimeOffResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TimeOffRequest r) {
        UUID tenantId = CurrentUser.from(jwt).tenantId();
        if (r.dateTo().isBefore(r.dateFrom())) {
            throw ApiException.badRequest("A data final deve ser igual ou depois da inicial");
        }
        if (r.professionalId() != null
                && professionals.findByIdAndTenantId(r.professionalId(), tenantId).isEmpty()) {
            throw ApiException.notFound("Profissional não encontrado");
        }
        return TimeOffResponse.from(repo.save(
                new TimeOff(tenantId, r.professionalId(), r.dateFrom(), r.dateTo(), r.reason())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        TimeOff t = repo.findByIdAndTenantId(id, CurrentUser.from(jwt).tenantId())
                .orElseThrow(() -> ApiException.notFound("Folga não encontrada"));
        repo.delete(t);
    }
}
