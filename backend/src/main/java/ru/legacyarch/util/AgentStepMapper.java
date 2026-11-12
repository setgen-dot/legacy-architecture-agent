package ru.legacyarch.util;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import ru.legacyarch.dto.response.AgentStepResponse;
import ru.legacyarch.entity.AgentStep;

@Mapper(componentModel = "spring", uses = JsonMapper.class, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AgentStepMapper {

    @Mapping(target = "sequence", source = "sequenceNumber")
    @Mapping(target = "tool", source = "toolName")
    @Mapping(target = "input", source = "inputJson", qualifiedByName = "jsonToObject")
    @Mapping(target = "output", source = "outputJson", qualifiedByName = "jsonToObject")
    AgentStepResponse toResponse(AgentStep step);
}
