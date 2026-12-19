package com.company.ems.module.io.controller;

import com.company.ems.common.R;
import com.company.ems.module.io.dto.ImportReport;
import com.company.ems.module.io.service.ExcelIOService;
import com.company.ems.security.CurrentOperator;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Excel 模板/导入/导出通用接口 /api/v1/io */
@RestController
@RequestMapping("/api/v1/io")
@RequiredArgsConstructor
public class IOController {
    private final ExcelIOService ioService;
    private final CurrentOperator currentOperator;

    /** 下载模板（动态表头，含枚举下拉、派生列灰显） */
    @GetMapping("/templates/{entityCode}")
    public void template(@PathVariable String entityCode, HttpServletResponse resp) throws IOException {
        byte[] bytes = ioService.template(entityCode);
        setDownload(resp, entityCode + "_导入模板.xlsx", bytes);
    }

    /** 上传预校验（不入库），返回校验报告 */
    @PostMapping("/import/preview")
    public R<ImportReport> preview(@RequestParam String entityCode, @RequestParam("file") MultipartFile file) {
        return R.ok(ioService.preview(entityCode, file));
    }

    /** 确认导入（带 batchNo，事务写入，幂等） */
    @PostMapping("/import/commit")
    public R<ImportReport> commit(@RequestParam String entityCode,
                                  @RequestParam String batchNo) {
        return R.ok(ioService.commit(entityCode, batchNo, currentOperator.id()));
    }

    /** 查询导入结果与错误回执 */
    @GetMapping("/import/result/{batchNo}")
    public R<ImportReport> result(@PathVariable String batchNo) {
        return R.ok(ioService.result(batchNo));
    }

    /** 导出（本期骨架：返回空模板数据，接入具体查询后替换） */
    @PostMapping("/export")
    public void export(@RequestParam String entityCode, HttpServletResponse resp) throws IOException {
        byte[] bytes = ioService.export(entityCode, java.util.List.of());
        setDownload(resp, entityCode + "_导出.xlsx", bytes);
    }

    private void setDownload(HttpServletResponse resp, String filename, byte[] bytes) throws IOException {
        resp.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        resp.setCharacterEncoding("utf-8");
        resp.setHeader("Content-Disposition", "attachment;filename*=utf-8''" +
                URLEncoder.encode(filename, StandardCharsets.UTF_8));
        resp.setContentLength(bytes.length);
        resp.getOutputStream().write(bytes);
        resp.getOutputStream().flush();
    }
}
