package cn.wolfcode.business.domain;

import cn.wolfcode.common.core.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/** RAG 知识库中的 Markdown 文档元数据。 */
@Data
@TableName("rag_knowledge_document")
public class RagKnowledgeDocument extends BaseEntity {
    public static final String DRAFT = "DRAFT";
    public static final String PENDING_REVIEW = "PENDING_REVIEW";
    public static final String PUBLISHED = "PUBLISHED";
    public static final String OFFLINE = "OFFLINE";
    public static final String FAILED = "FAILED";

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String documentName;
    private String originalName;
    private String storagePath;
    private String fileType;
    private Long fileSize;
    private String title;
    private Integer version;
    private String status;
    private String failureReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(exist = false)
    private Date publishedAt;
}
