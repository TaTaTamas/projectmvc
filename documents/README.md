# PDF Documents Directory

Place your PDF files in this directory. The MCP PDF Server will automatically discover and serve them to Claude.

## Usage

1. Copy your PDF files into this directory
2. The server will make them available as resources to Claude
3. Claude can read and search through all PDFs placed here

## Organization

You can organize PDFs in subdirectories - the server will recursively scan all folders.

Example structure:
```
documents/
├── research/
│   ├── paper1.pdf
│   └── paper2.pdf
├── manuals/
│   └── user-guide.pdf
└── reports/
    └── annual-report.pdf
```
