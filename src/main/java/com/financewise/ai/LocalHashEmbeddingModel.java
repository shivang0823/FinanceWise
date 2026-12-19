package com.financewise.ai;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Lightweight, deterministic local {@link EmbeddingModel} used strictly for the small static
 * {@code finance-guidelines.md} knowledge base inside {@code SimpleVectorStore}.
 *
 * <p>Why a local hashed bag-of-words embedding model instead of remote or ONNX embeddings:
 * <ul>
 *   <li>Google AI Studio's legacy {@code text-embedding-004} model was retired in early 2026 and
 *       Spring AI's OpenAI default ({@code text-embedding-ada-002}) is not supported there.</li>
 *   <li>Calling a remote {@code /embeddings} endpoint at startup would consume quota, slow cold
 *       starts, and crash startup when {@code AI_API_KEY} is missing or offline.</li>
 *   <li>Bundling local ONNX/Transformer models adds hundreds of MB of RAM/disk, which exceeds
 *       small free-tier cloud containers targeted in Phase 6.</li>
 * </ul>
 *
 * <p>How it works:
 * Each text is tokenized, stripped of common stopwords, lightly normalized for plurals/suffixes,
 * and mapped via signed feature hashing into a 512-dimension L2-normalized vector (unigrams +
 * adjacent bigrams). Cosine similarity inside {@code SimpleVectorStore} then ranks sections
 * reliably with zero network calls and negligible memory (~2 KB per section).
 */
public class LocalHashEmbeddingModel implements EmbeddingModel {

    private static final int DIMENSIONS = 512;
    private static final float UNIGRAM_WEIGHT = 1.0f;
    private static final float BIGRAM_WEIGHT = 1.5f;

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "how", "many", "much", "what", "with", "that", "this",
            "are", "you", "your", "from", "into", "can", "will", "need", "does", "have",
            "has", "had", "was", "were", "not", "but", "all", "any", "more", "most",
            "than", "then", "also", "over", "under", "very", "about", "should", "would",
            "could", "their", "they", "them", "there", "here", "when", "where", "which",
            "who", "why", "been", "being", "some", "such", "only", "each", "may", "own",
            "use", "used", "using", "keep", "keeps", "make", "take", "well", "just"
    );

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> instructions = request.getInstructions();
        List<Embedding> embeddings = new ArrayList<>(instructions.size());
        for (int i = 0; i < instructions.size(); i++) {
            embeddings.add(new Embedding(encode(instructions.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        if (document == null) {
            return new float[DIMENSIONS];
        }
        return encode(document.getText());
    }

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    private float[] encode(String text) {
        float[] vector = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            return vector;
        }

        List<String> tokens = tokenize(text);
        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);
            addHashedFeature(vector, token, UNIGRAM_WEIGHT);

            // Adjacent bigrams strengthen exact financial phrases like "emergency fund" or "debt ratio".
            if (i + 1 < tokens.size()) {
                addHashedFeature(vector, token + "_" + tokens.get(i + 1), BIGRAM_WEIGHT);
            }
        }

        normalizeL2(vector);
        return vector;
    }

    private List<String> tokenize(String text) {
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ");
        String[] rawTokens = cleaned.trim().split("\\s+");
        List<String> result = new ArrayList<>(rawTokens.length);

        for (String raw : rawTokens) {
            if (raw.length() < 2 || STOP_WORDS.contains(raw)) {
                continue;
            }
            String normalized = lightStem(raw);
            if (!normalized.isBlank() && !STOP_WORDS.contains(normalized)) {
                result.add(normalized);
            }
        }
        return result;
    }

    private String lightStem(String token) {
        if (token.length() > 4 && token.endsWith("ies")) {
            return token.substring(0, token.length() - 3) + "y";
        }
        if (token.length() > 5 && token.endsWith("ing")) {
            return token.substring(0, token.length() - 3);
        }
        if (token.length() > 5 && token.endsWith("es")) {
            return token.substring(0, token.length() - 2);
        }
        if (token.length() > 3 && token.endsWith("s") && !token.endsWith("ss")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }

    private void addHashedFeature(float[] vector, String feature, float weight) {
        // Compute a stable index and ±1 sign so hash collisions partially cancel out in expectation.
        int hash = feature.hashCode();
        int index = Math.floorMod(hash, DIMENSIONS);
        int signHash = (feature + "#sign").hashCode();
        float sign = (signHash & 1) == 0 ? 1.0f : -1.0f;
        vector[index] += sign * weight;
    }

    private void normalizeL2(float[] vector) {
        double sumSquares = 0.0;
        for (float value : vector) {
            sumSquares += value * value;
        }
        if (sumSquares == 0.0) {
            return;
        }
        float norm = (float) Math.sqrt(sumSquares);
        for (int i = 0; i < vector.length; i++) {
            vector[i] /= norm;
        }
    }
}
