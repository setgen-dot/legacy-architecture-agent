package ru.legacyarch.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.legacyarch.entity.AgentStep;

public interface AgentStepRepository extends JpaRepository<AgentStep, UUID> {
    List<AgentStep> findByRunIdOrderBySequenceNumber(UUID runId);
}
