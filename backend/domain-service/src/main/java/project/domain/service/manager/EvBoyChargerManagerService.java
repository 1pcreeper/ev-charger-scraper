package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.EvBoyCharger;
import project.domain.repository.EvBoyChargerRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.List;

@Service
public class EvBoyChargerManagerService extends AbstractBaseService<EvBoyCharger, Long> {
    private final EvBoyChargerRepository chargerRepository;

    @Autowired
    public EvBoyChargerManagerService(EvBoyChargerRepository chargerRepository) {
        super(chargerRepository, "EvBoyCharger");
        this.chargerRepository = chargerRepository;
    }

    public List<EvBoyCharger> findBySpotId(Long spotId) {
        return chargerRepository.findBySpotIdOrderByParkingLotAscIdAsc(spotId);
    }
}
