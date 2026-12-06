package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SpotSummaryDTO {
    private Long spotId;
    private String spotName;
    private Integer regionCode;
    private String serviceProviderName;
    private double latitude;
    private double longitude;
    private String address;
    private String parkingInstructions;
    private List<String> plugTypes;
    private String chargerTypesSummary;
    private Boolean isFreeParkingWhenCharging;
    private Boolean isPaidChargeExist;
    private Boolean isFreeChargeExist;
    private String freeOrPaidDescription;
    private String paidFeeDescription;
    private Instant lastSeenAt;
    private boolean active;
}
