package project.domain.repository;

import project.domain.model.entity.EvBoyCharger;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.List;

public interface EvBoyChargerRepository extends AbstractBaseRepository<EvBoyCharger, Long> {
    List<EvBoyCharger> findBySpotIdOrderByParkingLotAscIdAsc(Long spotId);
}
