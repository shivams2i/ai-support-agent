package com.shopeasy.agent.config;

import com.shopeasy.agent.tools.PublicTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MCP (Model Context Protocol) server.
 * Spring AI publishes every ToolCallbackProvider bean at the /mcp endpoint, so other AI apps
 * (Claude Desktop, Cursor, MCP Inspector...) can use our tools.
 *
 * We only expose the PUBLIC read-only tools (policy search, stock check).
 * Customer tools are not exposed because MCP clients have no customer login here.
 */
@Configuration
public class McpConfig {

    @Bean
    public ToolCallbackProvider mcpTools(PublicTools publicTools) {
        return MethodToolCallbackProvider.builder().toolObjects(publicTools).build();
    }
}
