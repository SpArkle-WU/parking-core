package cn.parkops.mcp.tools;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class KnowledgeReadOnlyMcpTools {
    private final List<Entry> entries = load();

    @Tool(description = "检索停车运营、设备规程和告警处置资料，只返回本地资料中的标题、版本和段落。")
    public List<Map<String, String>> searchKnowledge(
            @ToolParam(description = "要查询的停车运营或设备规程问题") String question) {
        String query = question == null ? "" : question.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return List.of();
        List<Map<String, String>> matches = new ArrayList<>();
        for (Entry entry : entries) {
            if (contains(entry.content(), query) || keywords(entry.content(), query)) {
                matches.add(Map.of("title", entry.title(), "source", entry.source(),
                        "version", entry.version(), "section", entry.section(), "content", entry.content()));
                if (matches.size() >= 4) break;
            }
        }
        return matches;
    }

    private static boolean contains(String content, String query) {
        return content.toLowerCase(Locale.ROOT).contains(query);
    }

    private static boolean keywords(String content, String query) {
        for (String token : query.split("\\s+|，|。|、|？|\\?")) {
            if (token.length() >= 2 && content.contains(token)) return true;
        }
        return false;
    }

    private static List<Entry> load() {
        List<Entry> result = new ArrayList<>();
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:knowledge/*.md");
            for (Resource resource : resources) parse(resource, result);
        } catch (IOException ignored) {
            return List.of();
        }
        return List.copyOf(result);
    }

    private static void parse(Resource resource, List<Entry> result) throws IOException {
        String text = resource.getContentAsString(StandardCharsets.UTF_8);
        String title = value(text, "title:", resource.getFilename());
        String version = value(text, "version:", "v1.0");
        String section = "";
        StringBuilder content = new StringBuilder();
        for (String line : text.split("\\R")) {
            if (line.startsWith("## ")) {
                if (content.length() > 0) result.add(new Entry(title, resource.getFilename(), version, section, content.toString().trim()));
                section = line.substring(3).trim();
                content.setLength(0);
            } else if (!line.startsWith("title:") && !line.startsWith("version:") && !line.startsWith("# ")) {
                content.append(line).append('\n');
            }
        }
        if (content.length() > 0) result.add(new Entry(title, resource.getFilename(), version, section, content.toString().trim()));
    }

    private static String value(String text, String prefix, String fallback) {
        for (String line : text.split("\\R")) if (line.startsWith(prefix)) return line.substring(prefix.length()).trim();
        return fallback;
    }

    private record Entry(String title, String source, String version, String section, String content) {}
}
