package project.domain.service.worker;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import project.domain.model.entity.enums.ScrapeTriggerSource;
import project.domain.service.common.EvBoyScrapeService;

@Component
@Slf4j
@ConditionalOnProperty(prefix = "evboy.scraper", name = "scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class EvBoyScrapeSchedulerWorker {
    private final EvBoyScrapeService scrapeService;

    @Autowired
    public EvBoyScrapeSchedulerWorker(EvBoyScrapeService scrapeService) {
        this.scrapeService = scrapeService;
    }

    @Scheduled(
            fixedDelayString = "${evboy.scraper.interval-ms:900000}",
            initialDelayString = "${evboy.scraper.interval-ms:900000}"
    )
    public void scheduledScrape() {
        try {
            scrapeService.triggerScrape(ScrapeTriggerSource.SCHEDULED, null);
        } catch (Exception exception) {
            log.warn("Scheduled EV-Boy scrape failed: {}", exception.getMessage());
        }
    }
}
