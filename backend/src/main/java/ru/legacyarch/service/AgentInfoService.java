package ru.legacyarch.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.legacyarch.config.AgentProperties;
import ru.legacyarch.dto.response.AgentInfoResponse;
import ru.legacyarch.dto.response.AgentLimitsResponse;
import ru.legacyarch.tools.RepositoryTools;

@Service
@RequiredArgsConstructor
public class AgentInfoService {

    private final AgentProperties properties;
    private final RepositoryTools repositoryTools;

    public AgentInfoResponse getInfo() {
        String model = properties.model().provider().equals("demo")
                ? "deterministic-demo" : properties.model().name();
        AgentLimitsResponse limits = new AgentLimitsResponse(properties.maxSteps(), properties.maxToolCalls(),
                properties.timeoutSeconds(), properties.maxContextChars(), properties.maxTotalTokens());

        return new AgentInfoResponse("Legacy Architecture Agent", "0.1.0", properties.model().provider(), model,
                repositoryTools.definitions().stream().map(RepositoryTools.Definition::name).toList(), limits);
    }
}
