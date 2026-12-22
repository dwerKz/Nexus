package ro.tuc.ds2026.repositories;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.tuc.ds2026.entities.DetectionRule;

public interface DetectionRuleRepository extends JpaRepository<DetectionRule, UUID> {
    Optional<DetectionRule> findFirstByCategoryAndEnabledTrueAndHostIdOrderByNameAsc(String category, UUID hostId);

    Optional<DetectionRule> findFirstByCategoryAndEnabledTrueAndHostIdIsNullOrderByNameAsc(String category);
}
