package cn.parkops.agent.knowledge;

import java.util.List;

/**
 * External retrieval backend. Failures must be distinguished from a successful
 * search with no relevant evidence so the caller does not undo relevance filtering.
 */
public interface KnowledgeVectorStore {
    List<KnowledgeSnippet> search(List<KnowledgeSnippet> snippets, String question, int limit);

    default KnowledgeSearchResult searchResult(List<KnowledgeSnippet> snippets, String question, int limit) {
        return new KnowledgeSearchResult(search(snippets, question, limit), "EXTERNAL", false, "");
    }
}
