package project.domain.model.dto.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScraperRawStationDTO {

    @JsonProperty("ChargerName")
    private String chargerName;

    @JsonProperty("ChargerAddress")
    private String chargerAddress;

    @JsonProperty("ParkingInstructions")
    private String parkingInstructions;

    @JsonProperty("IsFreeParkingWhenCharging")
    private Boolean isFreeParkingWhenCharging;

    @JsonProperty("ChargerAddressWithParkingInsturctions")
    private String chargerAddressWithParkingInstructions;

    @JsonProperty("Latitude")
    private Double latitude;

    @JsonProperty("Longitude")
    private Double longitude;

    @JsonProperty("IsPaidChargeExist")
    private Boolean isPaidChargeExist;

    @JsonProperty("IsFreeChargeExist")
    private Boolean isFreeChargeExist;

    @JsonProperty("FreeOrPaidDescription")
    private String freeOrPaidDescription;

    @JsonProperty("PaidFeeDescription")
    private String paidFeeDescription;

    @JsonProperty("Chargers")
    private List<ScraperRawChargerDTO> chargers;

    @JsonProperty("StationPlugTypes")
    private List<String> stationPlugTypes;

    @JsonProperty("ChargerTypes")
    private String chargerTypes;

    @JsonProperty("ServiceProvider")
    private String serviceProvider;

    @JsonProperty("Region")
    private Integer region;
}
