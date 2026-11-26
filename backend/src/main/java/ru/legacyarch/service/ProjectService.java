package ru.legacyarch.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import ru.legacyarch.dto.request.CreateProjectRequest;
import ru.legacyarch.dto.request.ImportGitProjectRequest;
import ru.legacyarch.dto.response.ProjectResponse;
import ru.legacyarch.entity.Project;
import ru.legacyarch.exception.ProjectNotFoundException;
import ru.legacyarch.repository.ProjectRepository;
import ru.legacyarch.util.ProjectMapper;
import ru.legacyarch.workspace.ProjectSourceImporter;
import ru.legacyarch.workspace.WorkspaceService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final WorkspaceService workspaceService;
    private final ProjectSourceImporter importer;

    @Transactional
    public ProjectResponse create(CreateProjectRequest request) throws IOException {
        return saveProject(request.name(), workspaceService.resolveProject(request.path()));
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ProjectResponse importZip(String name, MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            return importProject(name, source -> importer.importZip(file.getOriginalFilename(), input, source));
        }
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public ProjectResponse importGit(ImportGitProjectRequest request) throws IOException {
        return importProject(request.name(), source -> importer.importGit(request.url().strip(), source));
    }

    private ProjectResponse importProject(String name, ImportSource importSource) throws IOException {
        if (name.isBlank() || name.length() > 120) {
            throw new IllegalArgumentException("Введите название проекта длиной до 120 символов.");
        }
        Path source = importer.newSourceDirectory();
        try {
            importSource.writeTo(source);
            return saveProject(name, source);
        } catch (IOException | RuntimeException e) {
            try {
                ProjectSourceImporter.deleteTree(source);
            } catch (IOException cleanup) {
                e.addSuppressed(cleanup);
            }
            throw e;
        }
    }

    @FunctionalInterface
    private interface ImportSource {
        void writeTo(Path source) throws IOException;
    }

    private ProjectResponse saveProject(String name, Path source) {
        Project project = Project.builder()
                .name(name.strip())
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
