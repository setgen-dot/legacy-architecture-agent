package ru.legacyarch.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.legacyarch.dto.response.AgentInfoResponse;
import ru.legacyarch.service.AgentInfoService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/info")
public class AgentInfoController {

    private final AgentInfoService agentInfoService;

    @GetMapping
    public ResponseEntity<AgentInfoResponse> getInfo() {
        return ResponseEntity.ok(agentInfoService.getInfo());
    }
}
