package ru.legacyarch.agent;

import java.util.List;
import org.springframework.ai.chat.messages.*;
import ru.legacyarch.tools.RepositoryTools.Definition;

/** A single model turn only. The implementation must never execute tools. */
public interface ModelGateway {
    Turn next(List<Message> history, List<Definition> tools);
    record Turn(AssistantMessage message, long inputTokens, long outputTokens) {}
}
