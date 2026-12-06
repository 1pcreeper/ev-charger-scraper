package project.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import project.domain.model.entity.base.AbstractPersistableEntity;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, exclude = {"spot"})
@Entity
@Table(name = "ev_boy_chargers")
public class EvBoyCharger extends AbstractPersistableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "spot_id", nullable = false)
    private EvBoySpot spot;

    @Column(name = "charger_key", nullable = false, unique = true, length = 160)
    private String chargerKey;

    @Column(name = "external_charger_id", length = 64)
    private String externalChargerId;

    @Column(name = "parking_lot", length = 100)
    private String parkingLot;

    @Column(name = "charger_type", length = 64)
    private String chargerType;

    @Column(name = "charger_type_with_power", length = 100)
    private String chargerTypeWithPower;

    @Column(name = "power_kw", precision = 10, scale = 2)
    private BigDecimal powerKw;

    @Column(name = "charging_fee", precision = 12, scale = 4)
    private BigDecimal chargingFee;

    @Column(name = "charging_fee_unit", length = 64)
    private String chargingFeeUnit;

    @Column(name = "first_seen_at", nullable = false)
    private Instant firstSeenAt;

    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (firstSeenAt == null) {
            firstSeenAt = now;
        }
        if (lastSeenAt == null) {
            lastSeenAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
