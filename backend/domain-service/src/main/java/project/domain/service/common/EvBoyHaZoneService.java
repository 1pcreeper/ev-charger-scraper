package project.domain.service.common;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import project.domain.mapper.EvBoySupportMapper;
import project.domain.model.dto.objects.HaZoneDTO;
import project.domain.model.dto.request.HaZoneUpsertRequestDTO;
import project.domain.model.entity.EvBoyHaZone;
import project.domain.service.cache.EvBoyHaZoneCacheService;
import project.domain.service.checker.EvBoyQueryCheckerService;
import project.domain.service.manager.EvBoyHaZoneManagerService;

import java.util.List;

@Service
public class EvBoyHaZoneService {
    private final EvBoyHaZoneManagerService haZoneManagerService;
    private final EvBoyQueryCheckerService queryCheckerService;
    private final EvBoySupportMapper supportMapper;
    private final EvBoyHaZoneCacheService haZoneCacheService;

    @Autowired
    public EvBoyHaZoneService(
            EvBoyHaZoneManagerService haZoneManagerService,
            EvBoyQueryCheckerService queryCheckerService,
            EvBoySupportMapper supportMapper,
            EvBoyHaZoneCacheService haZoneCacheService
    ) {
        this.haZoneManagerService = haZoneManagerService;
        this.queryCheckerService = queryCheckerService;
        this.supportMapper = supportMapper;
        this.haZoneCacheService = haZoneCacheService;
    }

    @Transactional(readOnly = true)
    public List<HaZoneDTO> findAllActive() {
        return haZoneCacheService.findByKeyOrLoad(
                EvBoyHaZoneCacheService.ALL_ACTIVE_KEY,
                () -> haZoneManagerService.findAllActive().stream()
                        .map(supportMapper::toHaZoneDTO)
                        .toList()
        );
    }

    @Transactional(readOnly = true)
    public List<HaZoneDTO> findAllForAdmin() {
        return haZoneManagerService.findAllOrdered().stream()
                .map(supportMapper::toHaZoneDTO)
                .toList();
    }

    @Transactional
    public HaZoneDTO create(HaZoneUpsertRequestDTO requestDto) {
        queryCheckerService.checkHaZoneCodeAvailable(requestDto.getZoneCode(), null);
        EvBoyHaZone saved = haZoneManagerService.save(supportMapper.toHaZone(requestDto));
        haZoneCacheService.delete(EvBoyHaZoneCacheService.ALL_ACTIVE_KEY);
        return supportMapper.toHaZoneDTO(saved);
    }

    @Transactional
    public HaZoneDTO update(Long id, HaZoneUpsertRequestDTO requestDto) {
        EvBoyHaZone existing = haZoneManagerService.findById(id);
        queryCheckerService.checkHaZoneCodeAvailable(requestDto.getZoneCode(), id);
        existing.setZoneCode(requestDto.getZoneCode().trim());
        existing.setName(requestDto.getName().trim());
        existing.setLatitude(requestDto.getLatitude());
        existing.setLongitude(requestDto.getLongitude());
        existing.setActive(requestDto.isActive());
        EvBoyHaZone saved = haZoneManagerService.save(existing);
        haZoneCacheService.delete(EvBoyHaZoneCacheService.ALL_ACTIVE_KEY);
        return supportMapper.toHaZoneDTO(saved);
    }

    @Transactional
    public void delete(Long id) {
        haZoneManagerService.deleteById(id);
        haZoneCacheService.delete(EvBoyHaZoneCacheService.ALL_ACTIVE_KEY);
    }
}
