package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.EvBoyHaZone;
import project.domain.repository.EvBoyHaZoneRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.List;
import java.util.Optional;

@Service
public class EvBoyHaZoneManagerService extends AbstractBaseService<EvBoyHaZone, Long> {
    private final EvBoyHaZoneRepository haZoneRepository;

    @Autowired
    public EvBoyHaZoneManagerService(EvBoyHaZoneRepository haZoneRepository) {
        super(haZoneRepository, "EvBoyHaZone");
        this.haZoneRepository = haZoneRepository;
    }

    public List<EvBoyHaZone> findAllActive() {
        return haZoneRepository.findAllByActiveTrueOrderByZoneCodeAsc();
    }

    public List<EvBoyHaZone> findAllOrdered() {
        return haZoneRepository.findAllByOrderByZoneCodeAsc();
    }

    public Optional<EvBoyHaZone> findByZoneCode(String zoneCode) {
        return haZoneRepository.findByZoneCode(zoneCode);
    }
}
