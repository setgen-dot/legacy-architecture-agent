package ru.legacyarch.util;

import lombok.RequiredArgsConstructor;
import org.mapstruct.Named;
import org.springframework.stereotype.Component;
import ru.legacyarch.util.JsonCodec;

@Component
@RequiredArgsConstructor
public class JsonMapper {

    private final JsonCodec jsonCodec;

    @Named("jsonToObject")
    public Object toObject(String value) {
        return value == null ? null : jsonCodec.read(value, Object.class);
    }
}
