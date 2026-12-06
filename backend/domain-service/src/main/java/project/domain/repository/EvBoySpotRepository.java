package project.domain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import project.domain.model.entity.EvBoySpot;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.Optional;

public interface EvBoySpotRepository extends AbstractBaseRepository<EvBoySpot, Long> {

    Optional<EvBoySpot> findBySpotKey(String spotKey);

    @EntityGraph(attributePaths = {"serviceProvider"})
    @Query("SELECT s FROM EvBoySpot s WHERE s.id = :id")
    Optional<EvBoySpot> findWithProviderById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"serviceProvider"})
    @Query("""
            SELECT s FROM EvBoySpot s
            WHERE (:activeOnly = false OR s.active = true)
              AND (:regionCode IS NULL OR s.regionCode = :regionCode)
              AND (:providerId IS NULL OR s.serviceProvider.id = :providerId)
              AND (:searchPattern IS NULL
                   OR LOWER(s.name) LIKE :searchPattern ESCAPE '\\'
                   OR LOWER(COALESCE(s.address, '')) LIKE :searchPattern ESCAPE '\\')
            """)
    Page<EvBoySpot> search(
            @Param("searchPattern") String searchPattern,
            @Param("regionCode") Integer regionCode,
            @Param("providerId") Long providerId,
            @Param("activeOnly") boolean activeOnly,
            Pageable pageable
    );
}
