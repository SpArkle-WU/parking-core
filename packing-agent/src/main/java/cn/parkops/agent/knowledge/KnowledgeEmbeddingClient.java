package cn.parkops.agent.knowledge;

import java.util.List;

public interface KnowledgeEmbeddingClient {
    List<float[]> embed(List<String> texts);
}
