package com.example.mcppdf;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Service for managing and querying PDF documents
 */
public class PDFDocumentService {
    private static final Logger logger = LoggerFactory.getLogger(PDFDocumentService.class);
    private final Path documentsPath;

    public PDFDocumentService(Path documentsPath) {
        this.documentsPath = documentsPath;
        ensureDocumentsDirectory();
    }

    private void ensureDocumentsDirectory() {
        try {
            if (!Files.exists(documentsPath)) {
                Files.createDirectories(documentsPath);
                logger.info("Created documents directory: {}", documentsPath);
            }
        } catch (IOException e) {
            logger.error("Failed to create documents directory", e);
        }
    }

    /**
     * List all PDF files in the documents directory
     */
    public List<String> listPdfFiles() throws IOException {
        List<String> pdfFiles = new ArrayList<>();

        if (!Files.exists(documentsPath)) {
            return pdfFiles;
        }

        try (Stream<Path> paths = Files.walk(documentsPath)) {
            paths.filter(Files::isRegularFile)
                 .filter(p -> p.toString().toLowerCase().endsWith(".pdf"))
                 .forEach(p -> pdfFiles.add(documentsPath.relativize(p).toString()));
        }

        logger.debug("Found {} PDF files", pdfFiles.size());
        return pdfFiles;
    }

    /**
     * Extract text content from a PDF file
     */
    public String extractText(String filename) throws IOException {
        Path filePath = documentsPath.resolve(filename);

        if (!Files.exists(filePath)) {
            throw new IOException("PDF file not found: " + filename);
        }

        if (!filePath.startsWith(documentsPath)) {
            throw new IOException("Access denied: Path traversal attempt detected");
        }

        logger.debug("Extracting text from: {}", filePath);

        try (PDDocument document = Loader.loadPDF(filePath.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            logger.debug("Extracted {} characters from {}", text.length(), filename);
            return text;
        }
    }

    /**
     * Search for text across all PDF documents
     */
    public List<SearchResult> searchInPdfs(String query) throws IOException {
        List<SearchResult> results = new ArrayList<>();
        List<String> pdfFiles = listPdfFiles();

        logger.debug("Searching for '{}' in {} PDF files", query, pdfFiles.size());

        for (String filename : pdfFiles) {
            try {
                String content = extractText(filename);
                String lowerContent = content.toLowerCase();
                String lowerQuery = query.toLowerCase();

                int index = lowerContent.indexOf(lowerQuery);
                if (index != -1) {
                    // Extract a snippet around the match
                    int start = Math.max(0, index - 100);
                    int end = Math.min(content.length(), index + query.length() + 100);

                    String snippet = content.substring(start, end);
                    if (start > 0) {
                        snippet = "..." + snippet;
                    }
                    if (end < content.length()) {
                        snippet = snippet + "...";
                    }

                    results.add(new SearchResult(filename, snippet, index));
                    logger.debug("Found match in {}", filename);
                }
            } catch (Exception e) {
                logger.error("Error searching in file: {}", filename, e);
            }
        }

        logger.debug("Search completed. Found {} results", results.size());
        return results;
    }

    public Path getDocumentsPath() {
        return documentsPath;
    }

    /**
     * Result of a search operation
     */
    public record SearchResult(String filename, String snippet, int position) {
    }
}
