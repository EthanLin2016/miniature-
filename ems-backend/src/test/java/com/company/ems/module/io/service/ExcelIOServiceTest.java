package com.company.ems.module.io.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Excel 公式注入防护 + 分页上限常量（安全/性能回归） */
class ExcelIOServiceTest {

    @Test
    void 危险开头被转义为文本() {
        assertEquals("'=SUM(1+1)", ExcelIOService.escapeFormula("=SUM(1+1)"));
        assertEquals("'@import", ExcelIOService.escapeFormula("@import"));
        assertEquals("'+123", ExcelIOService.escapeFormula("+123"));
        assertEquals("'\tcmd", ExcelIOService.escapeFormula("\tcmd"));
        assertEquals("'\rcmd", ExcelIOService.escapeFormula("\rcmd"));
    }

    @Test
    void 普通文本与数值不受影响() {
        assertEquals("任务名称：烧结机改造", ExcelIOService.escapeFormula("任务名称：烧结机改造"));
        // 负号开头不误伤，避免把负数金额错误转义
        assertEquals("-100.00", ExcelIOService.escapeFormula("-100.00"));
        assertNull(ExcelIOService.escapeFormula(null));
        assertEquals("", ExcelIOService.escapeFormula(""));
    }

    @Test
    void 分页上限与插件maxLimit对齐() {
        assertEquals(500, com.company.ems.module.project.dto.TaskQueryDTO.MAX_PAGE_SIZE);
    }
}
