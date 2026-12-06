package project.domain.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import project.domain.model.entity.EvBoyScrape;
import project.domain.model.entity.enums.ScrapeStatus;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.Optional;

public interface EvBoyScrapeRepository extends AbstractBaseRepository<EvBoyScrape, Long> {
    Optional<EvBoyScrape> findFirstByStatusOrderByScrapedAtDesc(ScrapeStatus status);

    Page<EvBoyScrape> findAllByOrderByScrapedAtDesc(Pageable pageable);
}
