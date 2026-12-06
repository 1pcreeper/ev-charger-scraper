package project.domain.service.checker;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.exception.EntityAlreadyExistsException;
import project.domain.model.exception.PropertyInvalidException;
import project.domain.service.manager.EvBoyHaZoneManagerService;
import project.domain.service.manager.EvBoySpotManagerService;

import java.time.Duration;
import java.time.Instant;

@Service
public class EvBoyQueryCheckerService {
    private static final double MIN_RADIUS_METERS = 1.0;
    private static final double MAX_RADIUS_METERS = 50_000.0;
    private static final Duration MAX_SNAPSHOT_HISTORY_WINDOW = Duration.ofDays(31);

    private final EvBoySpotManagerService spotManagerService;
    private final EvBoyHaZoneManagerService haZoneManagerService;

    @Autowired
    public EvBoyQueryCheckerService(
            EvBoySpotManagerService spotManagerService,
            EvBoyHaZoneManagerService haZoneManagerService
    ) {
        this.spotManagerService = spotManagerService;
        this.haZoneManagerService = haZoneManagerService;
    }

    public void checkCoordinatesAndRadius(double latitude, double longitude, double radiusMeters) {
        if (latitude < -90.0 || latitude > 90.0) {
            throw new PropertyInvalidException("Latitude must be between -90 and 90");
        }
        if (longitude < -180.0 || longitude > 180.0) {
            throw new PropertyInvalidException("Longitude must be between -180 and 180");
        }
        checkRadius(radiusMeters);
    }

    public void checkRadius(double radiusMeters) {
        if (radiusMeters < MIN_RADIUS_METERS || radiusMeters > MAX_RADIUS_METERS) {
            throw new PropertyInvalidException("radiusMeters must be between 1 and 50000");
        }
    }

    public void checkTimeRange(Instant start, Instant end) {
        if (start == null || end == null) {
            throw new PropertyInvalidException("Both start and end timestamps are required");
        }
        if (!end.isAfter(start)) {
            throw new PropertyInvalidException("end must be after start");
        }
    }

    public void checkBoundedSnapshotRange(Instant start, Instant end) {
        checkTimeRange(start, end);
        if (Duration.between(start, end).compareTo(MAX_SNAPSHOT_HISTORY_WINDOW) > 0) {
            throw new PropertyInvalidException("Charger history query window cannot exceed 31 days");
        }
    }

    public void checkSpotExists(Long spotId) {
        spotManagerService.findById(spotId);
    }

    public void checkHaZoneCodeAvailable(String zoneCode, Long excludeId) {
        haZoneManagerService.findByZoneCode(zoneCode.trim())
                .filter(existing -> !existing.getId().equals(excludeId))
                .ifPresent(existing -> {
                    throw new EntityAlreadyExistsException("HA zone already exists with code: " + zoneCode);
                });
    }
}
