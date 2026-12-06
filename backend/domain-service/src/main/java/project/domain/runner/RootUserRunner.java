package project.domain.runner;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import project.domain.service.common.RootUserService;

@Component
@Order(1)
@ConditionalOnProperty(prefix = "bootstrap.root", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RootUserRunner implements CommandLineRunner {
    private final RootUserService rootUserService;

    @Autowired
    public RootUserRunner(RootUserService rootUserService) {
        this.rootUserService = rootUserService;
    }

    @Override
    public void run(String... args) {
        rootUserService.initialize();
    }
}
