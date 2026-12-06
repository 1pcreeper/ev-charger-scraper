package project.domain.controller.common.admin;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import project.domain.model.dto.base.response.APIBaseResponseDTO;
import project.domain.model.dto.objects.HaZoneDTO;
import project.domain.model.dto.request.HaZoneUpsertRequestDTO;
import project.domain.service.common.EvBoyHaZoneService;

import java.util.List;

@RestController
@RequestMapping("/admin/ha-zones")
@Secured("ADMIN")
public class AdminHaZoneController {
    private final EvBoyHaZoneService haZoneService;

    @Autowired
    public AdminHaZoneController(EvBoyHaZoneService haZoneService) {
        this.haZoneService = haZoneService;
    }

    @GetMapping
    public ResponseEntity<APIBaseResponseDTO<List<HaZoneDTO>>> findAll() {
        return ResponseEntity.ok(APIBaseResponseDTO.success(haZoneService.findAllForAdmin()));
    }

    @PostMapping
    public ResponseEntity<APIBaseResponseDTO<HaZoneDTO>> create(
            @RequestBody @Valid HaZoneUpsertRequestDTO requestDto
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(haZoneService.create(requestDto)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<APIBaseResponseDTO<HaZoneDTO>> update(
            @PathVariable Long id,
            @RequestBody @Valid HaZoneUpsertRequestDTO requestDto
    ) {
        return ResponseEntity.ok(APIBaseResponseDTO.success(haZoneService.update(id, requestDto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<APIBaseResponseDTO<Object>> delete(@PathVariable Long id) {
        haZoneService.delete(id);
        return ResponseEntity.ok(APIBaseResponseDTO.success(null));
    }
}
