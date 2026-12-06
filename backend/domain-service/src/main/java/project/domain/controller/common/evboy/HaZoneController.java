package project.domain.controller.common.evboy;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.objects.HaZoneDTO;
import project.domain.service.common.EvBoyHaZoneService;

import java.util.List;

@RestController
@RequestMapping("/ha-zones")
public class HaZoneController {
    private final EvBoyHaZoneService haZoneService;

    @Autowired
    public HaZoneController(EvBoyHaZoneService haZoneService) {
        this.haZoneService = haZoneService;
    }

    @GetMapping
    public ResponseEntity<APIBaseResponseDTO<List<HaZoneDTO>>> findAllActive() {
        return ResponseEntity.ok(APIBaseResponseDTO.success(haZoneService.findAllActive()));
    }
}
