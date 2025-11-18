# MCP PDF Server

A Model Context Protocol (MCP) server implementation in Java 25 that serves PDF documents as resources to Claude and other MCP clients.

## Features

- **PDF Resource Serving**: Exposes PDF files as MCP resources
- **Text Extraction**: Automatically extracts text content from PDFs
- **Search Functionality**: Search across all PDF documents via MCP tools
- **Recursive Directory Scanning**: Automatically discovers PDFs in subdirectories
- **Standard MCP Protocol**: Implements MCP specification via JSON-RPC over stdio

## Requirements

- Java 25 or higher
- Maven 3.9+

## Building

```bash
mvn clean package
```

This creates an executable JAR: `target/mcp-pdf-server-1.0.0.jar`

## Usage

### Running the Server

```bash
java -jar target/mcp-pdf-server-1.0.0.jar [documents-directory]
```

If no directory is specified, it defaults to `./documents`

### Adding PDF Files

1. Place your PDF files in the `documents` directory (or your specified directory)
2. The server will automatically discover them
3. Subdirectories are supported for organization

### Using with Claude Desktop

Add this configuration to your Claude Desktop config file:

**MacOS**: `~/Library/Application Support/Claude/claude_desktop_config.json`
**Windows**: `%APPDATA%\Claude\claude_desktop_config.json`

```json
{
  "mcpServers": {
    "pdf-docs": {
      "command": "java",
      "args": [
        "-jar",
        "/absolute/path/to/mcp-pdf-server-1.0.0.jar",
        "/absolute/path/to/documents"
      ]
    }
  }
}
```

### Using with Claude Code (MCP)

Add to your MCP configuration:

```json
{
  "mcpServers": {
    "pdf-docs": {
      "command": "java",
      "args": [
        "-jar",
        "/absolute/path/to/mcp-pdf-server-1.0.0.jar",
        "/absolute/path/to/documents"
      ]
    }
  }
}
```

## MCP Capabilities

### Resources

The server exposes each PDF file as a resource with:
- **URI**: `pdf:///filename.pdf`
- **MIME Type**: `application/pdf`
- **Content**: Extracted text content

Example:
```
pdf:///research/paper.pdf
pdf:///manuals/user-guide.pdf
```

### Tools

#### search_pdfs

Search for text across all PDF documents.

**Input**:
```json
{
  "query": "search term"
}
```

**Output**: List of matching files with context snippets

## Architecture

- **MCPPdfServer**: Main server implementing MCP protocol via JSON-RPC
- **PDFDocumentService**: Handles PDF operations (listing, reading, searching)
- Uses Apache PDFBox for PDF text extraction
- Communicates via stdin/stdout using JSON-RPC 2.0

## Development

### Project Structure

```
.
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/example/mcppdf/
│   │   │       ├── MCPPdfServer.java
│   │   │       └── PDFDocumentService.java
│   │   └── resources/
│   └── test/
│       └── java/
└── documents/
    └── (place your PDF files here)
```

### Testing

Run tests with:
```bash
mvn test
```

### Logging

Logs are written to stderr to avoid interfering with JSON-RPC on stdout.

## Security

- Path traversal protection prevents access outside the documents directory
- No network services are exposed
- Runs as a local process only

## License

MIT License

## Contributing

Contributions are welcome! Please submit pull requests or open issues.

## Troubleshooting

### Java Version

Ensure Java 25 is installed:
```bash
java -version
```

### Build Issues

If Maven can't find Java 25:
```bash
export JAVA_HOME=/path/to/java-25
mvn clean package
```

### PDF Not Appearing

- Check the file has `.pdf` extension
- Ensure the file is in the documents directory or subdirectory
- Check server logs (stderr) for errors

## References

- [Model Context Protocol Specification](https://spec.modelcontextprotocol.io/)
- [Apache PDFBox](https://pdfbox.apache.org/)
- [Claude Desktop MCP Documentation](https://docs.anthropic.com/claude/docs/model-context-protocol)
