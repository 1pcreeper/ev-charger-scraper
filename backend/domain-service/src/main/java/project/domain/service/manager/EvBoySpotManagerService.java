package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import project.domain.model.entity.EvBoySpot;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.repository.EvBoySpotRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.Optional;

@Service
public class EvBoySpotManagerService extends AbstractBaseService<EvBoySpot, Long> {
    private final EvBoySpotRepository spotRepository;

    @Autowired
    public EvBoySpotManagerService(EvBoySpotRepository spotRepository) {
        super(spotRepository, "EvBoySpot");
        this.spotRepository = spotRepository;
    }

    public Optional<EvBoySpot> findBySpotKey(String spotKey) {
        return spotRepository.findBySpotKey(spotKey);
    }

    public EvBoySpot findWithProviderById(Long id) {
        return spotRepository.findWithProviderById(id)
                .orElseThrow(() -> new ResourceNotFoundException("EvBoySpot not found by id : " + id));
    }

    public Page<EvBoySpot> search(
            String query,
            Integer regionCode,
            Long providerId,
            boolean activeOnly,
            Pageable pageable
    ) {
        String pattern = buildLikePattern(query);
        return spotRepository.search(pattern, regionCode, providerId, activeOnly, pageable);
    }

    private String buildLikePattern(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String escaped = query.trim()
                .toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
