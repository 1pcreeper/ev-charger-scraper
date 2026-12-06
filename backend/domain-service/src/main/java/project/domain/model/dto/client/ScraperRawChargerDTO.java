package project.domain.model.dto.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScraperRawChargerDTO {

    @JsonProperty("ChargerID")
    private String chargerId;

    @JsonProperty("ParkingLot")
    private String parkingLot;

    @JsonProperty("ChargerType")
    private String chargerType;

    @JsonProperty("IsAvailable")
    private Boolean isAvailable;

    @JsonProperty("ActualChargingStatus")
    private String actualChargingStatus;

    @JsonProperty("ChargingFee")
    private BigDecimal chargingFee;

    @JsonProperty("ChargingFeeUnit")
    private String chargingFeeUnit;

    @JsonProperty("ChargingPowerkW")
    private BigDecimal chargingPowerKw;

    @JsonProperty("ChargerTypeWithPower")
    private String chargerTypeWithPower;

    @JsonProperty("IsFakeAvailableStatus")
    private Boolean isFakeAvailableStatus;
}
