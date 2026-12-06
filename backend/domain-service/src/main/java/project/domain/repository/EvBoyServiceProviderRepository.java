package project.domain.repository;

import project.domain.model.entity.EvBoyServiceProvider;
import project.domain.repository.base.AbstractBaseRepository;

import java.util.Optional;

public interface EvBoyServiceProviderRepository extends AbstractBaseRepository<EvBoyServiceProvider, Long> {
    Optional<EvBoyServiceProvider> findByCode(String code);
}
