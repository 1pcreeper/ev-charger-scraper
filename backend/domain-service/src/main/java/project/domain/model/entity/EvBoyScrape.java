package project.domain.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import project.domain.model.entity.enums.ScrapeStatus;
import project.domain.model.entity.enums.ScrapeTriggerSource;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "ev_boy_scrapes")
public class EvBoyScrape {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "scraped_at", nullable = false)
    private Instant scrapedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "scrape_status")
    private ScrapeStatus status = ScrapeStatus.RUNNING;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "trigger_source", nullable = false, columnDefinition = "scrape_trigger_source")
    private ScrapeTriggerSource triggerSource;

    @Column(name = "triggered_by_user_id")
    private Long triggeredByUserId;

    @Builder.Default
    @Column(name = "spot_count", nullable = false)
    private int spotCount = 0;

    @Builder.Default
    @Column(name = "charger_count", nullable = false)
    private int chargerCount = 0;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (scrapedAt == null) {
            scrapedAt = now;
        }
    }
}
