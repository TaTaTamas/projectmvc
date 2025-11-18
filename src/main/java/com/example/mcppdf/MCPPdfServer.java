package com.example.mcppdf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * MCP PDF Server - Model Context Protocol server for serving PDF documents
 * Communicates via JSON-RPC over stdio
 */
public class MCPPdfServer {
    private static final Logger logger = LoggerFactory.getLogger(MCPPdfServer.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();
    private static final String SERVER_NAME = "mcp-pdf-server";
    private static final String SERVER_VERSION = "1.0.0";

    private final PDFDocumentService documentService;
    private final PrintWriter output;
    private final BufferedReader input;

    public MCPPdfServer(Path documentsPath) {
        this.documentService = new PDFDocumentService(documentsPath);
        this.output = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        this.input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

        // Redirect logger to stderr to avoid mixing with JSON-RPC on stdout
        System.setProperty("org.slf4j.simpleLogger.logFile", "System.err");
    }

    public void start() {
        logger.info("Starting MCP PDF Server...");
        logger.info("Documents path: {}", documentService.getDocumentsPath());

        try {
            String line;
            while ((line = input.readLine()) != null) {
                try {
                    JsonNode request = objectMapper.readTree(line);
                    JsonNode response = handleRequest(request);

                    if (response != null) {
                        output.println(objectMapper.writeValueAsString(response));
                        output.flush();
                    }
                } catch (Exception e) {
                    logger.error("Error processing request: {}", line, e);
                    JsonNode errorResponse = createErrorResponse(null, -32603,
                        "Internal error: " + e.getMessage());
                    output.println(objectMapper.writeValueAsString(errorResponse));
                    output.flush();
                }
            }
        } catch (Exception e) {
            logger.error("Fatal error in server loop", e);
        }

        logger.info("MCP PDF Server stopped");
    }

    private JsonNode handleRequest(JsonNode request) {
        String method = request.path("method").asText();
        JsonNode params = request.path("params");
        JsonNode id = request.path("id");

        logger.debug("Received request - method: {}, id: {}", method, id);

        return switch (method) {
            case "initialize" -> handleInitialize(id, params);
            case "resources/list" -> handleResourcesList(id);
            case "resources/read" -> handleResourcesRead(id, params);
            case "tools/list" -> handleToolsList(id);
            case "tools/call" -> handleToolsCall(id, params);
            default -> createErrorResponse(id, -32601, "Method not found: " + method);
        };
    }

    private JsonNode handleInitialize(JsonNode id, JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", "2024-11-05");

        ObjectNode serverInfo = objectMapper.createObjectNode();
        serverInfo.put("name", SERVER_NAME);
        serverInfo.put("version", SERVER_VERSION);
        result.set("serverInfo", serverInfo);

        ObjectNode capabilities = objectMapper.createObjectNode();
        capabilities.set("resources", objectMapper.createObjectNode());
        capabilities.set("tools", objectMapper.createObjectNode());
        result.set("capabilities", capabilities);

        return createSuccessResponse(id, result);
    }

    private JsonNode handleResourcesList(JsonNode id) {
        try {
            ArrayNode resources = objectMapper.createArrayNode();

            for (String pdfFile : documentService.listPdfFiles()) {
                ObjectNode resource = objectMapper.createObjectNode();
                resource.put("uri", "pdf:///" + pdfFile);
                resource.put("name", pdfFile);
                resource.put("mimeType", "application/pdf");
                resource.put("description", "PDF document: " + pdfFile);
                resources.add(resource);
            }

            ObjectNode result = objectMapper.createObjectNode();
            result.set("resources", resources);

            return createSuccessResponse(id, result);
        } catch (Exception e) {
            logger.error("Error listing resources", e);
            return createErrorResponse(id, -32603, "Error listing resources: " + e.getMessage());
        }
    }

    private JsonNode handleResourcesRead(JsonNode id, JsonNode params) {
        try {
            String uri = params.path("uri").asText();

            if (!uri.startsWith("pdf:///")) {
                return createErrorResponse(id, -32602, "Invalid URI scheme. Expected pdf:///");
            }

            String filename = uri.substring(7); // Remove "pdf:///"
            String content = documentService.extractText(filename);

            ArrayNode contents = objectMapper.createArrayNode();
            ObjectNode textContent = objectMapper.createObjectNode();
            textContent.put("uri", uri);
            textContent.put("mimeType", "text/plain");
            textContent.put("text", content);
            contents.add(textContent);

            ObjectNode result = objectMapper.createObjectNode();
            result.set("contents", contents);

            return createSuccessResponse(id, result);
        } catch (Exception e) {
            logger.error("Error reading resource", e);
            return createErrorResponse(id, -32603, "Error reading resource: " + e.getMessage());
        }
    }

    private JsonNode handleToolsList(JsonNode id) {
        ArrayNode tools = objectMapper.createArrayNode();

        ObjectNode searchTool = objectMapper.createObjectNode();
        searchTool.put("name", "search_pdfs");
        searchTool.put("description", "Search for text across all PDF documents");

        ObjectNode searchSchema = objectMapper.createObjectNode();
        searchSchema.put("type", "object");
        ObjectNode searchProps = objectMapper.createObjectNode();
        ObjectNode queryProp = objectMapper.createObjectNode();
        queryProp.put("type", "string");
        queryProp.put("description", "Search query text");
        searchProps.set("query", queryProp);
        searchSchema.set("properties", searchProps);
        ArrayNode required = objectMapper.createArrayNode();
        required.add("query");
        searchSchema.set("required", required);

        searchTool.set("inputSchema", searchSchema);
        tools.add(searchTool);

        ObjectNode result = objectMapper.createObjectNode();
        result.set("tools", tools);

        return createSuccessResponse(id, result);
    }

    private JsonNode handleToolsCall(JsonNode id, JsonNode params) {
        try {
            String toolName = params.path("name").asText();
            JsonNode arguments = params.path("arguments");

            if ("search_pdfs".equals(toolName)) {
                String query = arguments.path("query").asText();
                var results = documentService.searchInPdfs(query);

                ArrayNode content = objectMapper.createArrayNode();
                ObjectNode textResult = objectMapper.createObjectNode();
                textResult.put("type", "text");

                if (results.isEmpty()) {
                    textResult.put("text", "No results found for query: " + query);
                } else {
                    StringBuilder sb = new StringBuilder();
                    sb.append("Search results for '").append(query).append("':\n\n");
                    for (var result : results) {
                        sb.append("File: ").append(result.filename()).append("\n");
                        sb.append("Match: ").append(result.snippet()).append("\n\n");
                    }
                    textResult.put("text", sb.toString());
                }

                content.add(textResult);

                ObjectNode result = objectMapper.createObjectNode();
                result.set("content", content);

                return createSuccessResponse(id, result);
            } else {
                return createErrorResponse(id, -32602, "Unknown tool: " + toolName);
            }
        } catch (Exception e) {
            logger.error("Error calling tool", e);
            return createErrorResponse(id, -32603, "Error calling tool: " + e.getMessage());
        }
    }

    private JsonNode createSuccessResponse(JsonNode id, JsonNode result) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        response.set("id", id);
        response.set("result", result);
        return response;
    }

    private JsonNode createErrorResponse(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null && !id.isNull()) {
            response.set("id", id);
        }

        ObjectNode error = objectMapper.createObjectNode();
        error.put("code", code);
        error.put("message", message);
        response.set("error", error);

        return response;
    }

    public static void main(String[] args) {
        String documentsPath = args.length > 0 ? args[0] : "documents";
        Path path = Paths.get(documentsPath).toAbsolutePath();

        MCPPdfServer server = new MCPPdfServer(path);
        server.start();
    }
}
