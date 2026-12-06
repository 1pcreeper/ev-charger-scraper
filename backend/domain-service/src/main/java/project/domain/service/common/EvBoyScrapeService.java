package project.domain.service.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.client.ScraperClient;
import project.domain.mapper.EvBoySupportMapper;
import project.domain.mapper.PaginationMapper;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.client.ScraperScrapeResponseDTO;
import project.domain.model.dto.objects.ScrapeRunDTO;
import project.domain.model.entity.EvBoyScrape;
import project.domain.model.entity.enums.ScrapeTriggerSource;
import project.domain.model.exception.ResourceNotFoundException;
import project.domain.model.exception.StateConflictException;
import project.domain.properties.ScraperClientProperties;
import project.domain.service.manager.EvBoyScrapeManagerService;

import java.util.concurrent.locks.ReentrantLock;

@Service
@Slf4j
public class EvBoyScrapeService {
    private final ScraperClient scraperClient;
    private final ScraperClientProperties scraperClientProperties;
    private final EvBoyScrapeIngestionService ingestionService;
    private final EvBoyScrapeManagerService scrapeManagerService;
    private final EvBoySupportMapper supportMapper;
    private final PaginationMapper paginationMapper;
    private final ReentrantLock scrapeLock = new ReentrantLock();

    @Autowired
    public EvBoyScrapeService(
            ScraperClient scraperClient,
            ScraperClientProperties scraperClientProperties,
            EvBoyScrapeIngestionService ingestionService,
            EvBoyScrapeManagerService scrapeManagerService,
            EvBoySupportMapper supportMapper,
            PaginationMapper paginationMapper
    ) {
        this.scraperClient = scraperClient;
        this.scraperClientProperties = scraperClientProperties;
        this.ingestionService = ingestionService;
        this.scrapeManagerService = scrapeManagerService;
        this.supportMapper = supportMapper;
        this.paginationMapper = paginationMapper;
    }

    public ScrapeRunDTO triggerScrape(ScrapeTriggerSource source, Long actorUserId) {
        if (!scrapeLock.tryLock()) {
            throw new StateConflictException("An EV-Boy scrape is already running");
        }
        long startedNanos = System.nanoTime();
        EvBoyScrape run = ingestionService.startScrapeRun(source, actorUserId);
        try {
            ScraperScrapeResponseDTO response = scraperClient.scrapeEvBoy(scraperClientProperties.getApiKey());
            if (response == null || !response.isSuccess() || response.getStations() == null) {
                throw new IllegalStateException("Scraper service returned an empty or unsuccessful response");
            }
            EvBoyScrape completed = ingestionService.ingestAndComplete(
                    run.getId(),
                    response.getScrapedAt(),
                    response.getStations(),
                    startedNanos
            );
            log.info("Scrape run id={} completed source={} spots={} chargers={} durationMs={}",
                    completed.getId(), source, completed.getSpotCount(),
                    completed.getChargerCount(), completed.getDurationMs());
            return supportMapper.toScrapeRunDTO(completed);
        } catch (RuntimeException exception) {
            log.warn("Scrape run id={} failed source={} reason={}", run.getId(), source, exception.getMessage());
            ingestionService.markFailed(run.getId(), exception.getMessage(), startedNanos);
            throw exception;
        } finally {
            scrapeLock.unlock();
        }
    }

    @Transactional(readOnly = true)
    public ScrapeRunDTO findLatestReady() {
        EvBoyScrape latest = scrapeManagerService.findLatestReady()
                .orElseThrow(() -> new ResourceNotFoundException("No completed EV-Boy scrape runs yet"));
        return supportMapper.toScrapeRunDTO(latest);
    }

    @Transactional(readOnly = true)
    public PaginationBaseResponseDTO<ScrapeRunDTO> findHistory(Pageable pageable) {
        Page<EvBoyScrape> page = scrapeManagerService.findHistory(pageable);
        return paginationMapper.toDTO(page, supportMapper::toScrapeRunDTO);
    }
}
