package project.domain.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import project.domain.model.dto.client.ScraperScrapeResponseDTO;

@FeignClient(name = "ev-boy-scraper", url = "${clients.scraper.url}")
public interface ScraperClient {

    @PostMapping("/api/v1/scrape/ev-boy")
    ScraperScrapeResponseDTO scrapeEvBoy(
            @RequestHeader(value = "X-Scraper-Key", required = false) String apiKey
    );
}
