package project.domain.mapper;

import org.springframework.stereotype.Component;
import project.domain.model.dto.objects.ChargerHardwareDTO;
import project.domain.model.dto.objects.SpotSummaryDTO;
import project.domain.model.entity.EvBoyCharger;
import project.domain.model.entity.EvBoySpot;

@Component
public class EvBoySpotMapper {

    public SpotSummaryDTO toSpotSummaryDTO(EvBoySpot spot) {
        return SpotSummaryDTO.builder()
                .spotId(spot.getId())
                .spotName(spot.getName())
                .regionCode(spot.getRegionCode())
                .serviceProviderName(spot.getServiceProvider() != null ? spot.getServiceProvider().getName() : null)
                .latitude(spot.getLatitude())
                .longitude(spot.getLongitude())
                .address(spot.getAddress())
                .parkingInstructions(spot.getParkingInstructions())
                .plugTypes(spot.getPlugTypes())
                .chargerTypesSummary(spot.getChargerTypesSummary())
                .isFreeParkingWhenCharging(spot.getIsFreeParkingWhenCharging())
                .isPaidChargeExist(spot.getIsPaidChargeExist())
                .isFreeChargeExist(spot.getIsFreeChargeExist())
                .freeOrPaidDescription(spot.getFreeOrPaidDescription())
                .paidFeeDescription(spot.getPaidFeeDescription())
                .lastSeenAt(spot.getLastSeenAt())
                .active(spot.isActive())
                .build();
    }

    public ChargerHardwareDTO toChargerHardwareDTO(EvBoyCharger charger) {
        return ChargerHardwareDTO.builder()
                .chargerId(charger.getId())
                .externalChargerId(charger.getExternalChargerId())
                .parkingLot(charger.getParkingLot())
                .chargerType(charger.getChargerType())
                .chargerTypeWithPower(charger.getChargerTypeWithPower())
                .powerKw(charger.getPowerKw())
                .chargingFee(charger.getChargingFee())
                .chargingFeeUnit(charger.getChargingFeeUnit())
                .active(charger.isActive())
                .build();
    }
}
