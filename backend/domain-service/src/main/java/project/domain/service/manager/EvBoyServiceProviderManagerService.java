package project.domain.service.manager;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import project.domain.model.entity.EvBoyServiceProvider;
import project.domain.repository.EvBoyServiceProviderRepository;
import project.domain.service.base.AbstractBaseService;

import java.util.Optional;

@Service
public class EvBoyServiceProviderManagerService extends AbstractBaseService<EvBoyServiceProvider, Long> {
    private final EvBoyServiceProviderRepository providerRepository;

    @Autowired
    public EvBoyServiceProviderManagerService(EvBoyServiceProviderRepository providerRepository) {
        super(providerRepository, "ServiceProvider");
        this.providerRepository = providerRepository;
    }

    public Optional<EvBoyServiceProvider> findByCode(String code) {
        return providerRepository.findByCode(code);
    }
}
