package cn.wolfcode.business.controller;

import cn.wolfcode.business.domain.BusBpmnInfo;
import cn.wolfcode.business.service.IBusBpmnInfoService;
import cn.wolfcode.common.core.controller.BaseController;
import cn.wolfcode.common.core.domain.AjaxResult;
import cn.wolfcode.common.core.domain.R;
import cn.wolfcode.common.core.page.TableDataInfo;
import org.apache.commons.compress.utils.IOUtils;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.parameters.P;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

@RestController
@org.springframework.security.access.prepost.PreAuthorize("@ss.hasRole('admin')")
@RequestMapping("/business/bpmnInfo")
public class BusBpmnInfoController extends BaseController {

    @Autowired
    private IBusBpmnInfoService busBpmnInfoService;

    /**
     * 查询流程列表
     *
     * @param busBpmnInfo 流程图
     * @return 结果
     */
    @GetMapping("/list")
    public TableDataInfo list(BusBpmnInfo busBpmnInfo) {

        startPage();
        List<BusBpmnInfo> list = busBpmnInfoService.selectBusBpmnInfo(busBpmnInfo);
        return getDataTable(list);
    }

    /**
     * 文件上传
     *
     * @param file      传入的文件
     * @param bpmnLabel 文件名
     * @param bpmnType  文件类型
     * @param info      文件备注
     * @return 结果
     * @throws IOException 异常异常
     */
    @PostMapping
    public AjaxResult deploy(MultipartFile file,
                             @RequestParam String bpmnLabel,
                             @RequestParam Integer bpmnType,
                             @RequestParam String info) throws IOException {

       /*
         System.out.println(file.getOriginalFilename());
         System.out.println(bpmnType);
         System.out.println(info);
         */
        return AjaxResult.success(busBpmnInfoService.deploy(file, bpmnLabel, bpmnType, info));
    }

    /**
     * 查看流程文件或流程图
     *
     * @param id   busInfo表中id
     * @param type 流程类型 (xml 或者 png)
     * @return 根据不同类型显示文件还是图片
     */
    @GetMapping("/{id}/resources/{type}")
    public void getInfo(
            @PathVariable Long id,
            @PathVariable String type,
            HttpServletResponse response) throws IOException {

        // 获取资源输入流输入流
        InputStream inputStream = busBpmnInfoService.readResource(id, type);
        // 获取响应输出流输出流
        OutputStream outputStream = response.getOutputStream();
        // 输入流中的数据直接复制到输出流。相当于把服务器上的文件内容，通过网络发送给客户端。
        IOUtils.copy(inputStream, outputStream);
    }

    /**
     *  流程撤销 --> 删除对应流程定义和bus_bpmn_info记录
     * @param id 流程定义bus_bpmn_info 表id
     * @return 结果
     */
    @DeleteMapping("/{id}")
    public AjaxResult remove(@PathVariable Long id){

        if (id == null) {
            throw new RuntimeException("Id不存在");
        }
        return toAjax(busBpmnInfoService.deleteBusInfoById(id));
    }
}
