package project.domain.runner;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import project.domain.service.common.PredefinedUserService;

@Component
@Order(2)
@ConditionalOnProperty(
        prefix = "bootstrap.predefined-users",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class PredefinedUserRunner implements CommandLineRunner {
    private final PredefinedUserService predefinedUserService;

    @Autowired
    public PredefinedUserRunner(PredefinedUserService predefinedUserService) {
        this.predefinedUserService = predefinedUserService;
    }

    @Override
    public void run(String... args) {
        predefinedUserService.initialize();
    }
}
