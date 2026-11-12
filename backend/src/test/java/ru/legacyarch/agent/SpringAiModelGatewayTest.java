package ru.legacyarch.agent;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.UserMessage;
import ru.legacyarch.config.*;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.tools.RepositoryTools;
import static org.junit.jupiter.api.Assertions.*;

class SpringAiModelGatewayTest {
    @Test void adapterReturnsRequestedToolsWithoutExecutingAnAutomaticLoop() throws Exception {
        var requests = new AtomicInteger();
        var body = new AtomicReference<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            requests.incrementAndGet();
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = """
                {"id":"chatcmpl-test","object":"chat.completion","created":1700000000,"model":"test-model",
                 "choices":[{"index":0,"message":{"role":"assistant","content":null,"tool_calls":[
                   {"id":"call-1","type":"function","function":{"name":"list_files","arguments":"{}"}}
                 ]},"finish_reason":"tool_calls"}],"usage":{"prompt_tokens":10,"completion_tokens":5,"total_tokens":15}}
                """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            var props = new AgentProperties.Model("openai", "test-model", "test-key", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1");
            var gateway = new SpringAiModelGateway(props);
            var turn = gateway.next(List.of(new UserMessage("Inspect project")), new RepositoryTools(new JsonCodec()).definitions());
            assertEquals(1, requests.get());
            assertEquals("list_files", turn.message().getToolCalls().getFirst().name());
            assertEquals(10, turn.inputTokens());
            assertEquals(5, turn.outputTokens());
            assertEquals("test-model", new JsonCodec().tree(body.get()).path("model").asText());
            assertTrue(body.get().contains("analyze_java"));
            assertEquals(6000, new JsonCodec().tree(body.get()).path("max_completion_tokens").asInt());
        } finally { server.stop(0); }
    }
}
