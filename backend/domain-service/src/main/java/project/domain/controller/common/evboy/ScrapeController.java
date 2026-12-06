package project.domain.controller.common.evboy;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.base.response.PaginationBaseResponseDTO;
import project.domain.model.dto.objects.ScrapeRunDTO;
import project.domain.model.entity.User;
import project.domain.model.entity.enums.ScrapeTriggerSource;
import project.domain.service.common.EvBoyScrapeService;

@RestController
@RequestMapping("/scrapes")
public class ScrapeController {
    private final EvBoyScrapeService scrapeService;

    @Autowired
    public ScrapeController(EvBoyScrapeService scrapeService) {
        this.scrapeService = scrapeService;
    }

    @PostMapping("/trigger")
    @Secured("ADMIN")
    public ResponseEntity<APIBaseResponseDTO<ScrapeRunDTO>> triggerScrape(Authentication authentication) {
        Long actorUserId = (authentication != null && authentication.getPrincipal() instanceof User user)
                ? user.getId()
                : null;
        return ResponseEntity.ok(APIBaseResponseDTO.success(
                scrapeService.triggerScrape(ScrapeTriggerSource.MANUAL, actorUserId)
        ));
    }

    @GetMapping("/latest")
    public ResponseEntity<APIBaseResponseDTO<ScrapeRunDTO>> findLatestReady() {
        return ResponseEntity.ok(APIBaseResponseDTO.success(scrapeService.findLatestReady()));
    }

    @GetMapping
    public ResponseEntity<APIBaseResponseDTO<PaginationBaseResponseDTO<ScrapeRunDTO>>> findHistory(
            @PageableDefault Pageable pageable
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(scrapeService.findHistory(pageable)));
    }
}
