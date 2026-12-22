package com.talentmatch.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class JsonColumn {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonColumn() {
    }

    public static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value == null ? java.util.List.of() : value);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not write JSON column", ex);
        }
    }

    public static <T> T read(String json, TypeReference<T> type) {
        try {
            if (json == null || json.isBlank()) {
                return MAPPER.readValue("[]", type);
            }
            return MAPPER.readValue(json, type);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not read JSON column", ex);
        }
    }
}
