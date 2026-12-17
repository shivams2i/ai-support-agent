package com.shopeasy.agent.agent;

import java.util.LinkedHashMap;
import java.util.Map;

// Small helper to build event maps like {"type": "token", "text": "Hi"}.
public final class Events {

    private Events() {
    }

    public static Map<String, Object> of(String type, Object... keyValues) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", type);
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            event.put((String) keyValues[i], keyValues[i + 1]);
        }
        return event;
    }
}
