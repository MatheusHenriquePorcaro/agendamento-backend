package br.com.marcai.marcai.tenant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/** Um "tenant" é um cliente do Marcai (ex.: uma barbearia). Todos os dados pertencem a um tenant. */
@Entity
@Table(name = "tenants")
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String slug;

    @Column(nullable = false)
    private String timezone = "America/Sao_Paulo";

    @Column(name = "opening_time", nullable = false)
    private LocalTime openingTime = LocalTime.of(9, 0);

    @Column(name = "closing_time", nullable = false)
    private LocalTime closingTime = LocalTime.of(18, 0);

    @Column(name = "working_days", nullable = false)
    private String workingDays = "1,2,3,4,5,6";

    @Enumerated(EnumType.STRING)
    @Column(name = "subscription_status", nullable = false)
    private SubscriptionStatus subscriptionStatus = SubscriptionStatus.TRIAL;

    @Column(name = "stripe_customer_id")
    private String stripeCustomerId;

    @Column(name = "trial_ends_at", nullable = false)
    private Instant trialEndsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Tenant() {}

    public Tenant(String name, String slug, Instant trialEndsAt) {
        this.name = name;
        this.slug = slug;
        this.trialEndsAt = trialEndsAt;
    }

    /** O tenant pode usar o sistema? (assinatura ativa ou teste grátis ainda válido) */
    public boolean isOperational(Instant now) {
        return switch (subscriptionStatus) {
            case ACTIVE -> true;
            case TRIAL -> now.isBefore(trialEndsAt);
            default -> false;
        };
    }

    public boolean worksOn(DayOfWeek day) {
        for (String part : workingDays.split(",")) {
            if (part.trim().equals(String.valueOf(day.getValue()))) return true;
        }
        return false;
    }

    public void updateSettings(String timezone, LocalTime opening, LocalTime closing, String workingDays) {
        this.timezone = timezone;
        this.openingTime = opening;
        this.closingTime = closing;
        this.workingDays = workingDays;
    }

    public String getWorkingDays() { return workingDays; }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getSlug() { return slug; }
    public String getTimezone() { return timezone; }
    public LocalTime getOpeningTime() { return openingTime; }
    public LocalTime getClosingTime() { return closingTime; }
    public SubscriptionStatus getSubscriptionStatus() { return subscriptionStatus; }
    public String getStripeCustomerId() { return stripeCustomerId; }
    public Instant getTrialEndsAt() { return trialEndsAt; }

    public void setSubscriptionStatus(SubscriptionStatus s) { this.subscriptionStatus = s; }
    public void setStripeCustomerId(String id) { this.stripeCustomerId = id; }
}
