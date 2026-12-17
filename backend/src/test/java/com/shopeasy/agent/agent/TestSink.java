package com.shopeasy.agent.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Collects events in a list so tests can check them.
public class TestSink implements EventSink {

    public final List<Map<String, Object>> events = new ArrayList<>();
    public boolean closed = false;

    @Override
    public boolean send(Map<String, Object> event) {
        events.add(event);
        return true;
    }

    @Override
    public void close() {
        closed = true;
    }

    public List<String> types() {
        return events.stream().map(e -> (String) e.get("type")).toList();
    }

    public Map<String, Object> first(String type) {
        return events.stream().filter(e -> type.equals(e.get("type"))).findFirst()
                .orElseThrow(() -> new AssertionError("No event of type " + type + " in " + types()));
    }
}
