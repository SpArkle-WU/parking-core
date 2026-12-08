package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.RagKnowledgeDocument;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

public interface IRagKnowledgeDocumentService extends IService<RagKnowledgeDocument> {
    List<RagKnowledgeDocument> selectList(RagKnowledgeDocument query);
    RagKnowledgeDocument upload(MultipartFile file, String title, String remark) throws IOException;
    boolean review(Long id, boolean approved, String reason);
    boolean publish(Long id);
    boolean offline(Long id);
}
