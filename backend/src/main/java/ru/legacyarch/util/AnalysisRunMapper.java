package ru.legacyarch.util;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import ru.legacyarch.dto.response.AnalysisRunResponse;
import ru.legacyarch.entity.AnalysisRun;

@Mapper(componentModel = "spring", uses = JsonMapper.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AnalysisRunMapper {

    @Mapping(target = "model", source = "modelName")
    @Mapping(target = "result", source = "resultJson", qualifiedByName = "jsonToObject")
    AnalysisRunResponse toResponse(AnalysisRun run);
}
