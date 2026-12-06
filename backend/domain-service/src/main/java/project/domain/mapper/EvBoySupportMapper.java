package project.domain.mapper;

import org.springframework.stereotype.Component;
import project.domain.model.dto.objects.HaZoneDTO;
import project.domain.model.dto.objects.ScrapeRunDTO;
import project.domain.model.dto.request.HaZoneUpsertRequestDTO;
import project.domain.model.entity.EvBoyHaZone;
import project.domain.model.entity.EvBoyScrape;

@Component
public class EvBoySupportMapper {

    public HaZoneDTO toHaZoneDTO(EvBoyHaZone zone) {
        return HaZoneDTO.builder()
                .id(zone.getId())
                .zoneCode(zone.getZoneCode())
                .name(zone.getName())
                .latitude(zone.getLatitude())
                .longitude(zone.getLongitude())
                .active(zone.isActive())
                .build();
    }

    public EvBoyHaZone toHaZone(HaZoneUpsertRequestDTO requestDto) {
        return EvBoyHaZone.builder()
                .zoneCode(requestDto.getZoneCode().trim())
                .name(requestDto.getName().trim())
                .latitude(requestDto.getLatitude())
                .longitude(requestDto.getLongitude())
                .active(requestDto.isActive())
                .build();
    }

    public ScrapeRunDTO toScrapeRunDTO(EvBoyScrape scrape) {
        return ScrapeRunDTO.builder()
                .id(scrape.getId())
                .scrapedAt(scrape.getScrapedAt())
                .completedAt(scrape.getCompletedAt())
                .status(scrape.getStatus())
                .triggerSource(scrape.getTriggerSource())
                .spotCount(scrape.getSpotCount())
                .chargerCount(scrape.getChargerCount())
                .durationMs(scrape.getDurationMs())
                .errorMessage(scrape.getErrorMessage())
                .build();
    }
}
