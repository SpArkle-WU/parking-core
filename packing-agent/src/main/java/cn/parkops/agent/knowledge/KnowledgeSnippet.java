package cn.parkops.agent.knowledge;

import java.util.List;

public record KnowledgeSnippet(String title, String source, String version, String section,
                               String content, int score, List<String> matchedTerms, String citation) {
    public KnowledgeSnippet {
        matchedTerms = matchedTerms == null ? List.of() : List.copyOf(matchedTerms);
    }
}
