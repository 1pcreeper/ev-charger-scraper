package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargerSnapshotPointDTO {
    private Instant scrapedAt;
    private boolean available;
    private boolean inUse;
    private boolean fakeAvailableStatus;
    private String actualChargingStatus;
    private BigDecimal chargingFee;
    private String chargingFeeUnit;
}
