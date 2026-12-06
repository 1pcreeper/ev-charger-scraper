package project.domain.runner;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import project.domain.model.entity.enums.ScrapeTriggerSource;
import project.domain.service.common.EvBoyScrapeService;

import java.util.concurrent.CompletableFuture;

@Component
@Order(3)
@Slf4j
@ConditionalOnProperty(prefix = "evboy.scraper", name = "run-on-startup", havingValue = "true")
public class EvBoyScrapeRunner implements CommandLineRunner {
    private final EvBoyScrapeService scrapeService;

    @Autowired
    public EvBoyScrapeRunner(EvBoyScrapeService scrapeService) {
        this.scrapeService = scrapeService;
    }

    @Override
    public void run(String... args) {
        CompletableFuture.runAsync(() -> {
            try {
                scrapeService.triggerScrape(ScrapeTriggerSource.STARTUP, null);
            } catch (Exception exception) {
                log.warn("Startup EV-Boy scrape failed (scheduler will retry): {}", exception.getMessage());
            }
        });
    }
}
