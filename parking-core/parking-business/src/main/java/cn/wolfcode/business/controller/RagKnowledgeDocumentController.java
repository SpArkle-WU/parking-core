package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.RagKnowledgeDocument;
import cn.wolfcode.business.service.IRagKnowledgeDocumentService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/business/knowledge")
public class RagKnowledgeDocumentController extends BaseController {
    private final IRagKnowledgeDocumentService service;

    public RagKnowledgeDocumentController(IRagKnowledgeDocumentService service) { this.service = service; }

    @PreAuthorize("@ss.hasPermi('business:knowledge:list')")
    @GetMapping("/list")
    public TableDataInfo list(RagKnowledgeDocument query) { startPage(); return getDataTable(service.selectList(query)); }

    @PreAuthorize("@ss.hasPermi('business:knowledge:add')")
    @PostMapping("/upload")
    public AjaxResult upload(@RequestPart("file") MultipartFile file,
                             @RequestParam(required = false) String title,
                             @RequestParam(required = false) String remark) throws IOException {
        return success(service.upload(file, title, remark));
    }

    @PreAuthorize("@ss.hasPermi('business:knowledge:review')")
    @PutMapping("/{id}/review")
    public AjaxResult review(@PathVariable Long id, @RequestParam boolean approved, @RequestParam(required = false) String reason) {
        return toAjax(service.review(id, approved, reason));
    }

    @PreAuthorize("@ss.hasPermi('business:knowledge:publish')")
    @PutMapping("/{id}/publish")
    public AjaxResult publish(@PathVariable Long id) { return toAjax(service.publish(id)); }

    @PreAuthorize("@ss.hasPermi('business:knowledge:offline')")
    @PutMapping("/{id}/offline")
    public AjaxResult offline(@PathVariable Long id) { return toAjax(service.offline(id)); }

    @PreAuthorize("@ss.hasPermi('business:knowledge:remove')")
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id) { return toAjax(service.removeById(id)); }
}
