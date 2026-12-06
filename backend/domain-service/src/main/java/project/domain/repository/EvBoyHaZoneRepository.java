package project.domain.repository;

import project.domain.model.entity.EvBoyHaZone;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.List;
import java.util.Optional;

public interface EvBoyHaZoneRepository extends AbstractBaseRepository<EvBoyHaZone, Long> {
    List<EvBoyHaZone> findAllByActiveTrueOrderByZoneCodeAsc();

    List<EvBoyHaZone> findAllByOrderByZoneCodeAsc();

    Optional<EvBoyHaZone> findByZoneCode(String zoneCode);
}
