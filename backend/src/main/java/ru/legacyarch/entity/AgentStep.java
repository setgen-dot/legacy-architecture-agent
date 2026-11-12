package ru.legacyarch.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "agent_steps")
public class AgentStep {

    @Id
    @Builder.Default
    private UUID id = UUID.randomUUID();

    @Column(name = "run_id", nullable = false)
    private UUID runId;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(nullable = false, length = 32)
    private String kind;

    @Column(name = "tool_name", length = 80)
    private String toolName;

    @Column(name = "input_json", columnDefinition = "text")
    private String inputJson;

    @Column(name = "output_json", columnDefinition = "text")
    private String outputJson;

    @Column(nullable = false)
    private boolean success;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
