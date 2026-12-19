package com.financewise.ai;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * In-memory RAG knowledge base powered by Spring AI's {@link SimpleVectorStore}.
 *
 * <p>Lifecycle:
 * <ol>
 *   <li><b>Document Loading:</b> Reads {@code classpath:finance-guidelines.md} on startup.</li>
 *   <li><b>Chunking:</b> Splits the Markdown file cleanly by {@code ##} headings into focused
 *       {@link Document} chunks, storing each heading title in {@code metadata["section"]}.</li>
 *   <li><b>Embedding:</b> Uses {@link LocalHashEmbeddingModel} directly (not registered as a
 *       global Spring bean to avoid colliding with OpenAI auto-configuration) so startup stays
 *       100% offline, deterministic, and RAM-safe.</li>
 *   <li><b>Similarity Search:</b> Retrieves the {@code topK} closest guideline sections for any
 *       user query so {@code AiCoachService} can ground Gemini prompts with relevant principles.</li>
 * </ol>
 */
@Service
public class KnowledgeBaseService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseService.class);
    private static final String GUIDELINES_PATH = "finance-guidelines.md";
    private static final String SECTION_PREFIX = "## ";

    private final Resource guidelinesResource;
    private final SimpleVectorStore vectorStore;

    public KnowledgeBaseService() {
        this(new ClassPathResource(GUIDELINES_PATH));
    }

    // Package-friendly/testable constructor so unit tests can load without booting Spring.
    public KnowledgeBaseService(Resource guidelinesResource) {
        this.guidelinesResource = guidelinesResource;
        this.vectorStore = SimpleVectorStore.builder(new LocalHashEmbeddingModel()).build();
    }

    @PostConstruct
    public void loadGuidelines() {
        try {
            String markdown = guidelinesResource.getContentAsString(StandardCharsets.UTF_8);
            List<Document> documents = splitMarkdownSections(markdown);
            if (!documents.isEmpty()) {
                vectorStore.add(documents);
            }
            log.info("[RAG] Loaded {} finance guideline sections into SimpleVectorStore", documents.size());
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to load finance guidelines knowledge base: " + GUIDELINES_PATH, ex);
        }
    }

    /**
     * Runs cosine similarity search against the loaded guideline sections.
     */
    public List<Document> searchGuidelines(String query, int topK) {
        if (query == null || query.isBlank() || topK <= 0) {
            return List.of();
        }
        SearchRequest request = SearchRequest.builder()
                .query(query.trim())
                .topK(topK)
                .build();
        List<Document> results = vectorStore.similaritySearch(request);
        return results == null ? List.of() : results;
    }

    /**
     * Helper to extract clean, ordered section titles from retrieved guideline documents.
     */
    public List<String> extractSectionTitles(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        return documents.stream()
                .map(doc -> doc.getMetadata().get("section"))
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(String::trim)
                .filter(title -> !title.isEmpty())
                .distinct()
                .toList();
    }

    /**
     * Splits a Markdown document into one Spring AI {@link Document} per {@code ##} section.
     */
    private List<Document> splitMarkdownSections(String markdown) {
        List<Document> documents = new ArrayList<>();
        String[] lines = markdown.split("\\R");

        String currentTitle = null;
        StringBuilder currentBody = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith(SECTION_PREFIX)) {
                flushSection(documents, currentTitle, currentBody);
                currentTitle = line.substring(SECTION_PREFIX.length()).trim();
                currentBody.setLength(0);
            } else if (currentTitle != null) {
                currentBody.append(line).append('\n');
            }
        }
        flushSection(documents, currentTitle, currentBody);

        return documents;
    }

    private void flushSection(List<Document> documents, String title, StringBuilder body) {
        if (title == null || title.isBlank()) {
            return;
        }
        String trimmedBody = body.toString().trim();
        if (trimmedBody.isEmpty()) {
            return;
        }
        // Including the heading in the document text helps similarity search match section titles directly.
        String chunkText = title + "\n" + trimmedBody;
        Map<String, Object> metadata = Map.of(
                "section", title,
                "source", GUIDELINES_PATH
        );
        documents.add(new Document(chunkText, metadata));
    }
}
