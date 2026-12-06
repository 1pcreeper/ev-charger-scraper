package project.domain.model.dto.objects;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChargerHardwareDTO {
    private Long chargerId;
    private String externalChargerId;
    private String parkingLot;
    private String chargerType;
    private String chargerTypeWithPower;
    private BigDecimal powerKw;
    private BigDecimal chargingFee;
    private String chargingFeeUnit;
    private boolean active;
}
