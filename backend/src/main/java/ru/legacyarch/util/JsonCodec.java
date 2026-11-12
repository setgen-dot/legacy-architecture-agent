package ru.legacyarch.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class JsonCodec {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    public String write(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException("Cannot serialize data", e); }
    }
    public JsonNode tree(String value) {
        try { return mapper.readTree(value); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Expected valid JSON", e); }
    }
    public <T> T read(String value, Class<T> type) {
        try { return mapper.readValue(value, type); }
        catch (JsonProcessingException e) { throw new IllegalArgumentException("Invalid JSON structure", e); }
    }
}
