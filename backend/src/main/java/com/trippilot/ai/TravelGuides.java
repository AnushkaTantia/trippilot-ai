package com.trippilot.ai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

/**
 * Retrieval for the AI: finds the passages of our own guides that are closest in meaning to a
 * question. The guides are small enough to be indexed in memory; a larger collection would use a
 * vector database behind the same VectorStore interface.
 */
@Component
class TravelGuides {

    record Passage(String guide, String text) { }

    private static final int RESULTS = 4;
    private static final double MIN_SIMILARITY = 0.3;

    private final EmbeddingModel embeddings;
    private VectorStore index;

    TravelGuides(EmbeddingModel embeddings) {
        this.embeddings = embeddings;
    }

    List<Passage> search(String question) {
        return index().similaritySearch(SearchRequest.builder().query(question).topK(RESULTS)
                .similarityThreshold(MIN_SIMILARITY).build()).stream()
                .map(document -> new Passage(document.getMetadata().get("guide").toString(), document.getText()))
                .toList();
    }

    /** Built on first use, so that starting the app needs no AI key and costs nothing. */
    private synchronized VectorStore index() {
        if (index == null) {
            VectorStore created = SimpleVectorStore.builder(embeddings).build();
            created.add(passages());
            index = created;
        }
        return index;
    }

    /** One passage per "## " section, with the guide's title so it makes sense on its own. */
    static List<Document> passages() {
        List<Document> passages = new ArrayList<>();
        try {
            for (Resource file : new PathMatchingResourcePatternResolver().getResources("classpath:knowledge/*.md")) {
                String[] sections = file.getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n")
                        .split("\n## ");
                String title = sections[0].replaceFirst("^# ", "").strip();
                for (int i = 1; i < sections.length; i++) {
                    passages.add(new Document(title + ": " + sections[i].strip(), Map.of("guide", title)));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("The travel guides could not be read", e);
        }
        return passages;
    }
}
