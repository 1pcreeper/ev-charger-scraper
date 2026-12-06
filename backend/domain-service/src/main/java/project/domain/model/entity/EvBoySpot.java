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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import project.domain.model.entity.base.AbstractPersistableEntity;

import java.time.Instant;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, exclude = {"serviceProvider"})
@Entity
@Table(name = "ev_boy_spots")
public class EvBoySpot extends AbstractPersistableEntity {

    @Column(name = "spot_key", nullable = false, unique = true, length = 320)
    private String spotKey;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "region_code")
    private Integer regionCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_provider_id")
    private EvBoyServiceProvider serviceProvider;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "address", columnDefinition = "TEXT")
    private String address;

    @Column(name = "parking_instructions", columnDefinition = "TEXT")
    private String parkingInstructions;

    @Column(name = "address_with_parking_instructions", columnDefinition = "TEXT")
    private String addressWithParkingInstructions;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "plug_types", nullable = false, columnDefinition = "TEXT[]")
    private List<String> plugTypes = List.of();

    @Column(name = "charger_types_summary", length = 100)
    private String chargerTypesSummary;

    @Column(name = "is_free_parking_when_charging")
    private Boolean isFreeParkingWhenCharging;

    @Column(name = "is_paid_charge_exist")
    private Boolean isPaidChargeExist;

    @Column(name = "is_free_charge_exist")
    private Boolean isFreeChargeExist;

    @Column(name = "free_or_paid_description", length = 100)
    private String freeOrPaidDescription;

    @Column(name = "paid_fee_description", length = 255)
    private String paidFeeDescription;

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
