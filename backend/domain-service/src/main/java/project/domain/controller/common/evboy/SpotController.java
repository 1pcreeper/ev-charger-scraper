package project.domain.controller.common.evboy;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.objects.SpotSummaryDTO;
import project.domain.model.dto.response.GeoUsageOverviewResponseDTO;
import project.domain.model.dto.response.SpotDetailResponseDTO;
import project.domain.model.entity.enums.TimeGranularity;
import project.domain.service.common.EvBoySpotService;

import java.time.Instant;

@RestController
@RequestMapping("/spots")
public class SpotController {
    private final EvBoySpotService spotService;

    @Autowired
    public SpotController(EvBoySpotService spotService) {
        this.spotService = spotService;
    }

    @GetMapping
    public ResponseEntity<APIBaseResponseDTO<PaginationBaseResponseDTO<SpotSummaryDTO>>> searchSpots(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Integer regionCode,
            @RequestParam(required = false) Long providerId,
            @RequestParam(defaultValue = "true") boolean activeOnly,
            @PageableDefault Pageable pageable
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                spotService.searchSpots(q, regionCode, providerId, activeOnly, pageable)
        ));
    }

    @GetMapping("/{spotId}")
    public ResponseEntity<APIBaseResponseDTO<SpotDetailResponseDTO>> findSpotDetail(
            @PathVariable Long spotId
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(spotService.findSpotDetail(spotId)));
    }

    @GetMapping("/nearby")
    public ResponseEntity<APIBaseResponseDTO<GeoUsageOverviewResponseDTO>> findNearbySpotsUsage(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "2500") double radiusMeters,
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "DAY") TimeGranularity granularity
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                spotService.findNearbySpotsUsage(lat, lng, radiusMeters, start, end, granularity)
        ));
    }

    @GetMapping("/ha-nearby")
    public ResponseEntity<APIBaseResponseDTO<GeoUsageOverviewResponseDTO>> findHaNearbySpotsUsage(
            @RequestParam(defaultValue = "500") double radiusMeters,
            @RequestParam(required = false) String zoneCode,
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "DAY") TimeGranularity granularity
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                spotService.findHaNearbySpotsUsage(radiusMeters, zoneCode, start, end, granularity)
        ));
    }
}
