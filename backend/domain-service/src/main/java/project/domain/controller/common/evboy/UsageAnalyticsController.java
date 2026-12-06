package project.domain.controller.common.evboy;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.response.SpotChargersHistoryResponseDTO;
import project.domain.model.dto.response.SpotHourlyProfileResponseDTO;
import project.domain.model.dto.response.SpotUsageTimelineResponseDTO;
import project.domain.model.entity.enums.DayTypeFilter;
import project.domain.model.entity.enums.TimeGranularity;
import project.domain.service.common.EvBoyUsageAnalyticsService;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

@RestController
@RequestMapping("/spots/{spotId}")
public class UsageAnalyticsController {
    private final EvBoyUsageAnalyticsService analyticsService;

    @Autowired
    public UsageAnalyticsController(EvBoyUsageAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/usage/timeline")
    public ResponseEntity<APIBaseResponseDTO<SpotUsageTimelineResponseDTO>> getSpotTimeline(
            @PathVariable Long spotId,
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "DAY") TimeGranularity granularity
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                analyticsService.getSpotTimeline(spotId, start, end, granularity)
        ));
    }

    @GetMapping("/usage/hourly-profile")
    public ResponseEntity<APIBaseResponseDTO<SpotHourlyProfileResponseDTO>> getSpotHourlyProfile(
            @PathVariable Long spotId,
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "ALL") DayTypeFilter dayFilter
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                analyticsService.getSpotHourlyProfile(spotId, start, end, dayFilter)
        ));
    }

    @GetMapping("/usage/hourly-profile/export")
    public ResponseEntity<byte[]> exportSpotHourlyProfileCsv(
            @PathVariable Long spotId,
            @RequestParam Instant start,
            @RequestParam Instant end,
            @RequestParam(defaultValue = "ALL") DayTypeFilter dayFilter
    ) {
        String csv = analyticsService.exportSpotHourlyProfileCsv(spotId, start, end, dayFilter);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("spot-" + spotId + "-hourly-flow.csv")
                .build());
        return ResponseEntity.ok()
                .headers(headers)
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/chargers/history")
    public ResponseEntity<APIBaseResponseDTO<SpotChargersHistoryResponseDTO>> getSpotChargersHistory(
            @PathVariable Long spotId,
            @RequestParam Instant start,
            @RequestParam Instant end
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                analyticsService.getSpotChargersHistory(spotId, start, end)
        ));
    }
}
