package cn.wolfcode.business.service.impl;

import cn.wolfcode.business.domain.RagKnowledgeDocument;
import cn.wolfcode.business.mapper.RagKnowledgeDocumentMapper;
import cn.wolfcode.business.service.IRagKnowledgeDocumentService;
import cn.wolfcode.common.config.VehicleCoveConfig;
import cn.wolfcode.common.utils.SecurityUtils;
import cn.wolfcode.common.utils.StringUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class RagKnowledgeDocumentServiceImpl extends ServiceImpl<RagKnowledgeDocumentMapper, RagKnowledgeDocument>
        implements IRagKnowledgeDocumentService {
    private static final long MAX_SIZE = 10 * 1024 * 1024L;

    @Override
    public List<RagKnowledgeDocument> selectList(RagKnowledgeDocument query) {
        LambdaQueryWrapper<RagKnowledgeDocument> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotEmpty(query.getDocumentName())) wrapper.like(RagKnowledgeDocument::getDocumentName, query.getDocumentName());
        if (StringUtils.isNotEmpty(query.getStatus())) wrapper.eq(RagKnowledgeDocument::getStatus, query.getStatus());
        wrapper.orderByDesc(RagKnowledgeDocument::getCreateTime);
        return list(wrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RagKnowledgeDocument upload(MultipartFile file, String title, String remark) throws IOException {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("请上传 Markdown 文件");
        if (file.getSize() > MAX_SIZE) throw new IllegalArgumentException("Markdown 文件不能超过 10MB");
        String original = safeName(file.getOriginalFilename());
        String extension = extension(original);
        if (!("md".equals(extension) || "markdown".equals(extension))) {
            throw new IllegalArgumentException("仅支持 .md 或 .markdown 文件");
        }
        String idName = UUID.randomUUID().toString().replace("-", "") + ".md";
        Path pending = resolveRoot().resolve("pending").resolve(idName);
        Files.createDirectories(pending.getParent());
        file.transferTo(pending.toFile());

        RagKnowledgeDocument document = new RagKnowledgeDocument();
        document.setDocumentName(original);
        document.setOriginalName(original);
        document.setStoragePath(relative(pending));
        document.setFileType(extension);
        document.setFileSize(file.getSize());
        document.setTitle(StringUtils.isEmpty(title) ? original : title.trim());
        document.setVersion(1);
        document.setStatus(RagKnowledgeDocument.PENDING_REVIEW);
        document.setRemark(remark);
        document.setCreateBy(SecurityUtils.getUsername());
        document.setCreateTime(new Date());
        save(document);
        return document;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean review(Long id, boolean approved, String reason) {
        RagKnowledgeDocument document = require(id);
        if (!RagKnowledgeDocument.PENDING_REVIEW.equals(document.getStatus())) throw new IllegalArgumentException("只有待审核文档可以审核");
        document.setStatus(approved ? RagKnowledgeDocument.DRAFT : RagKnowledgeDocument.FAILED);
        document.setFailureReason(approved ? null : (StringUtils.isEmpty(reason) ? "审核未通过" : reason));
        document.setUpdateBy(SecurityUtils.getUsername());
        document.setUpdateTime(new Date());
        return updateById(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publish(Long id) {
        RagKnowledgeDocument document = require(id);
        if (!(RagKnowledgeDocument.DRAFT.equals(document.getStatus()) || RagKnowledgeDocument.OFFLINE.equals(document.getStatus()))) {
            throw new IllegalArgumentException("只有已审核或已下线文档可以发布");
        }
        moveTo(document, resolveRoot().resolve("published"));
        document.setStatus(RagKnowledgeDocument.PUBLISHED);
        document.setFailureReason(null);
        document.setUpdateBy(SecurityUtils.getUsername());
        document.setUpdateTime(new Date());
        return updateById(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean offline(Long id) {
        RagKnowledgeDocument document = require(id);
        if (!RagKnowledgeDocument.PUBLISHED.equals(document.getStatus())) throw new IllegalArgumentException("只有已发布文档可以下线");
        moveTo(document, resolveRoot().resolve("offline"));
        document.setStatus(RagKnowledgeDocument.OFFLINE);
        document.setUpdateBy(SecurityUtils.getUsername());
        document.setUpdateTime(new Date());
        return updateById(document);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeById(java.io.Serializable id) {
        RagKnowledgeDocument document = getById(id);
        if (document != null) deleteFile(document);
        return super.removeById(id);
    }

    private RagKnowledgeDocument require(Long id) {
        RagKnowledgeDocument document = getById(id);
        if (document == null) throw new IllegalArgumentException("知识库文档不存在");
        return document;
    }

    private void moveTo(RagKnowledgeDocument document, Path directory) {
        try {
            Path source = absolute(document.getStoragePath());
            Files.createDirectories(directory);
            Path target = directory.resolve(source.getFileName().toString());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            document.setStoragePath(relative(target));
        } catch (IOException exception) {
            document.setStatus(RagKnowledgeDocument.FAILED);
            document.setFailureReason(exception.getMessage());
            throw new IllegalStateException("知识库文件移动失败", exception);
        }
    }

    private void deleteFile(RagKnowledgeDocument document) {
        try { Files.deleteIfExists(absolute(document.getStoragePath())); } catch (IOException ignored) { }
    }

    private Path resolveRoot() { return Paths.get(VehicleCoveConfig.getProfile(), "knowledge").toAbsolutePath().normalize(); }
    private Path absolute(String path) { return resolveRoot().resolve(path).normalize(); }
    private String relative(Path path) { return resolveRoot().relativize(path.toAbsolutePath().normalize()).toString().replace('\\', '/'); }
    private String safeName(String name) {
        if (StringUtils.isEmpty(name)) throw new IllegalArgumentException("文件名不能为空");
        String safe = Paths.get(name).getFileName().toString();
        if (!safe.equals(name.replace('\\', '/').substring(name.replace('\\', '/').lastIndexOf('/') + 1))) throw new IllegalArgumentException("文件名不合法");
        return safe;
    }
    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
