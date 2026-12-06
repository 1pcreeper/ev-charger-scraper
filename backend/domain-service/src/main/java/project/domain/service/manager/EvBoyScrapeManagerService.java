package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import project.domain.model.entity.EvBoyScrape;
import project.domain.model.entity.enums.ScrapeStatus;
import project.domain.repository.EvBoyScrapeRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.Optional;

@Service
public class EvBoyScrapeManagerService extends AbstractBaseService<EvBoyScrape, Long> {
    private final EvBoyScrapeRepository scrapeRepository;

    @Autowired
    public EvBoyScrapeManagerService(EvBoyScrapeRepository scrapeRepository) {
        super(scrapeRepository, "EvBoyScrape");
        this.scrapeRepository = scrapeRepository;
    }

    public Optional<EvBoyScrape> findLatestReady() {
        return scrapeRepository.findFirstByStatusOrderByScrapedAtDesc(ScrapeStatus.READY);
    }

    public Page<EvBoyScrape> findHistory(Pageable pageable) {
        return scrapeRepository.findAllByOrderByScrapedAtDesc(pageable);
    }
}
