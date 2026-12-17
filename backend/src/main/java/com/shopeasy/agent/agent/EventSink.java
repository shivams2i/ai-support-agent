package com.shopeasy.agent.agent;

import java.util.Map;

/**
 * Where the agent sends its live events (tokens, tool calls, approvals...).
 * In the app this writes to an SSE stream; in tests it just collects events in a list.
 */
public interface EventSink {

    // Returns false if the client is gone (for example the browser tab was closed).
    boolean send(Map<String, Object> event);

    // Called when this part of the run is finished (completed, stopped or waiting for approval).
    void close();
}
