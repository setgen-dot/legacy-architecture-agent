package ru.legacyarch.agent;

import java.time.Duration;
import java.util.*;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.*;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import ru.legacyarch.config.AgentProperties;
import ru.legacyarch.tools.RepositoryTools.Definition;

/** Spring AI performs exactly one provider request; our AgentHarness owns the loop. */
public final class SpringAiModelGateway implements ModelGateway {
    private final OpenAiChatModel model;
    public SpringAiModelGateway(AgentProperties.Model props) {
        if (props.apiKey() == null || props.apiKey().isBlank())
            throw new IllegalArgumentException("OPENAI_API_KEY is required when LLM_PROVIDER=openai");
        var options = OpenAiChatOptions.builder().apiKey(props.apiKey())
            .baseUrl(props.baseUrl()).model(props.name()).maxCompletionTokens(6000)
            .timeout(Duration.ofSeconds(45)).maxRetries(0).parallelToolCalls(false).build();
        model = OpenAiChatModel.builder().options(options).build();
    }
    @Override public Turn next(List<Message> history, List<Definition> tools) {
        List<ToolCallback> callbacks = tools.stream().map(definition -> (ToolCallback) new ToolCallback() {
            @Override public ToolDefinition getToolDefinition() {
                return ToolDefinition.builder().name(definition.name()).description(definition.description())
                    .inputSchema(definition.schema()).build();
            }
            @Override public String call(String input) {
                throw new IllegalStateException("Only AgentHarness may execute tools");
            }
        }).toList();
        var options = model.getOptions().mutate().toolCallbacks(callbacks).build();
        // No ChatClient / ToolCallingAdvisor: no framework-managed agent loop.
        var response = model.call(new Prompt(history, options));
        if (response == null || response.getResult() == null) throw new IllegalStateException("LLM returned an empty response");
        var usage = response.getMetadata().getUsage();
        return new Turn(response.getResult().getOutput(),
            usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens(),
            usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens());
    }
}
