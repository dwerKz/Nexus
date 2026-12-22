package ro.tuc.ds2026;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import ro.tuc.ds2026.entities.DetectionRule;
import ro.tuc.ds2026.repositories.DetectionRuleRepository;

@Component
public class DefaultRulesInitializer implements CommandLineRunner {
    private final DetectionRuleRepository repository;

    public DefaultRulesInitializer(DetectionRuleRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) {
            return;
        }
        DetectionRule cpu = new DetectionRule();
        cpu.setName("CPU usage threshold");
        cpu.setCategory("INFRASTRUCTURE");
        cpu.setSeverity("MEDIUM");
        cpu.setParametersJson("{\"cpuThreshold\":90,\"ramThreshold\":90,\"diskThreshold\":90,\"apiResponseMsThreshold\":1000}");
        repository.save(cpu);

        DetectionRule login = new DetectionRule();
        login.setName("Repeated failed login attempts");
        login.setCategory("SECURITY");
        login.setSeverity("HIGH");
        login.setParametersJson("{\"failureThreshold\":5,\"windowMinutes\":5}");
        repository.save(login);
    }
}
