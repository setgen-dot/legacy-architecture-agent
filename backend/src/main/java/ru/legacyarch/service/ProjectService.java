package ru.legacyarch.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.legacyarch.dto.request.CreateProjectRequest;
import ru.legacyarch.dto.response.ProjectResponse;
import ru.legacyarch.entity.Project;
import ru.legacyarch.exception.ProjectNotFoundException;
import ru.legacyarch.repository.ProjectRepository;
import ru.legacyarch.util.ProjectMapper;
import ru.legacyarch.workspace.WorkspaceService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final WorkspaceService workspaceService;

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) throws IOException {
        Path source = workspaceService.resolveProject(request.path());
        Project project = Project.builder()
                .name(request.name().trim())
                .sourcePath(source.toString())
                .build();

        Project savedProject = projectRepository.save(project);
        return projectMapper.toResponse(savedProject);
    }

    public List<ProjectResponse> getAll(int page) {
        if (page < 0) {
            throw new IllegalArgumentException("Номер страницы не может быть отрицательным.");
        }
        PageRequest pageable = PageRequest.of(page, 50, Sort.by(Sort.Direction.DESC, "createdAt"));
        return projectRepository.findAll(pageable).stream().map(projectMapper::toResponse).toList();
    }

    public ProjectResponse getById(UUID id) {
        return projectMapper.toResponse(getEntityById(id));
    }

    public Project getEntityById(UUID id) {
        return projectRepository.findById(id).orElseThrow(() -> new ProjectNotFoundException(id));
    }
}
