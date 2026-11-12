package ru.legacyarch.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.legacyarch.agent.ArchitectureResult;
import ru.legacyarch.config.AgentProperties;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.dto.request.StartAnalysisRequest;
import ru.legacyarch.dto.response.AgentStepResponse;
import ru.legacyarch.dto.response.AnalysisRunResponse;
import ru.legacyarch.dto.response.SourceFileResponse;
import ru.legacyarch.entity.AnalysisRun;
import ru.legacyarch.entity.Project;
import ru.legacyarch.exception.AnalysisNotCompletedException;
import ru.legacyarch.exception.SnapshotNotReadyException;
import ru.legacyarch.repository.AnalysisRunRepository;
import ru.legacyarch.repository.AgentStepRepository;
import ru.legacyarch.tools.RepositoryTools;
import ru.legacyarch.util.AgentStepMapper;
import ru.legacyarch.util.AnalysisRunMapper;
import ru.legacyarch.util.ArchitectureReportFormatter;
import ru.legacyarch.workspace.WorkspaceService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisService {

    private final ProjectService projectService;
    private final AgentExecutionService executionService;
    private final AnalysisRunStateService stateService;
    private final AnalysisRunRepository runRepository;
    private final AgentStepRepository stepRepository;
    private final AnalysisRunMapper runMapper;
    private final AgentStepMapper stepMapper;
    private final RepositoryTools repositoryTools;
    private final AgentProperties properties;
    private final JsonCodec jsonCodec;
    private final ArchitectureReportFormatter reportFormatter;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public AnalysisRunResponse start(UUID projectId, StartAnalysisRequest request) {
        Project project = projectService.getEntityById(projectId);
        AnalysisRun run = executionService.submit(project, request.task().trim());
        return runMapper.toResponse(run);
    }

    public List<AnalysisRunResponse> getByProjectId(UUID projectId, int page) {
        projectService.getEntityById(projectId);
        if (page < 0) {
            throw new IllegalArgumentException("Номер страницы не может быть отрицательным.");
        }
        PageRequest pageable = PageRequest.of(page, 50, Sort.by(Sort.Direction.DESC, "createdAt"));
        return runRepository.findByProjectId(projectId, pageable).stream().map(runMapper::toResponse).toList();
    }

    public AnalysisRunResponse getById(UUID id) {
        return runMapper.toResponse(stateService.getById(id));
    }

    @Transactional
    public AnalysisRunResponse cancel(UUID id) {
        return runMapper.toResponse(stateService.cancel(id));
    }

    public List<AgentStepResponse> getSteps(UUID id) {
        stateService.getById(id);
        return stepRepository.findByRunIdOrderBySequenceNumber(id).stream().map(stepMapper::toResponse).toList();
    }

    public SourceFileResponse getSource(UUID id, String path, int startLine, int maxLines) throws IOException {
        AnalysisRun run = stateService.getById(id);
        if (run.getSnapshotHash() == null) {
            throw new SnapshotNotReadyException();
        }
        Path directory = properties.snapshotsRoot().toAbsolutePath().normalize().resolve(id.toString());
        WorkspaceService.SourceFile[] manifest = jsonCodec.read(
                Files.readString(directory.resolve("manifest.json")), WorkspaceService.SourceFile[].class);
        WorkspaceService.Snapshot snapshot = new WorkspaceService.Snapshot(
                directory.resolve("source").toRealPath(), List.of(manifest), run.getSnapshotHash());

        String arguments = jsonCodec.write(Map.of("path", path, "startLine", startLine, "maxLines", maxLines));
        String result = repositoryTools.execute("read_file", arguments, snapshot, () -> {});
        return jsonCodec.read(result, SourceFileResponse.class);
    }

    public String getReport(UUID id) {
        AnalysisRun run = stateService.getById(id);
        if (run.getStatus() != AnalysisRun.Status.COMPLETED) {
            throw new AnalysisNotCompletedException();
        }
        ArchitectureResult result = jsonCodec.read(run.getResultJson(), ArchitectureResult.class);
        return reportFormatter.format(run, result);
    }
}
