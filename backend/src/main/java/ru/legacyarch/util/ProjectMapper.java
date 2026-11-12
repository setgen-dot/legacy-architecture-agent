package ru.legacyarch.util;

import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.legacyarch.dto.response.ProjectResponse;
import ru.legacyarch.entity.Project;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface ProjectMapper {
    ProjectResponse toResponse(Project project);
}
