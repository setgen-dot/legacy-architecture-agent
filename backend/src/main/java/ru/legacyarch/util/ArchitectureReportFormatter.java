package ru.legacyarch.util;

import org.springframework.stereotype.Component;
import ru.legacyarch.agent.ArchitectureResult;
import ru.legacyarch.entity.AnalysisRun;

@Component
public class ArchitectureReportFormatter {

    public String format(AnalysisRun run, ArchitectureResult result) {
        StringBuilder report = new StringBuilder("# Архитектура проекта\n\n");
        report.append("Режим: ").append(run.getProvider()).append("; модель: ").append(run.getModelName()).append("\n\n")
                .append("Снимок SHA-256: `").append(run.getSnapshotHash()).append("`\n\n")
                .append(result.summary()).append("\n\n## Компоненты\n\n");

        for (ArchitectureResult.Component component : result.components()) {
            report.append("### ").append(component.name()).append("\n\n")
                    .append(component.description()).append("\n\n")
                    .append("Основание: ").append(component.basis()).append("\n\n");
            for (ArchitectureResult.Evidence evidence : component.evidence()) {
                report.append("- ");
                appendEvidence(report, evidence);
                report.append("\n");
            }
            report.append("\n");
        }

        report.append("## Зависимости\n\n");
        for (ArchitectureResult.Dependency dependency : result.dependencies()) {
            report.append("- ").append(dependency.sourceId()).append(" → ").append(dependency.targetId())
                    .append(" (").append(dependency.type()).append(", ").append(dependency.basis()).append(")");
            for (ArchitectureResult.Evidence evidence : dependency.evidence()) {
                report.append("; ");
                appendEvidence(report, evidence);
            }
            report.append("\n");
        }

        report.append("\n## Ограничения\n\n");
        for (String limitation : result.limitations()) {
            report.append("- ").append(limitation).append("\n");
        }
        return report.toString();
    }

    private void appendEvidence(StringBuilder report, ArchitectureResult.Evidence evidence) {
        report.append("`").append(evidence.path()).append(":")
                .append(evidence.startLine()).append("–").append(evidence.endLine()).append("`");
    }
}
