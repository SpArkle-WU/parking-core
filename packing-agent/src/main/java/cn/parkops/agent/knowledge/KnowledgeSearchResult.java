package cn.parkops.agent.knowledge;

import java.util.List;

/** Availability is independent of relevance: an empty successful search is not a failure. */
public record KnowledgeSearchResult(List<KnowledgeSnippet> matches, String retrievalMode,
                                    boolean degraded, String reason) {
    public KnowledgeSearchResult {
        matches = List.copyOf(matches);
    }
    public boolean noAnswer() { return matches.isEmpty(); }
}
