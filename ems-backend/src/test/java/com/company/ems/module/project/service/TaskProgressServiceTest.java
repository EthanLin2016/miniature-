package com.company.ems.module.project.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A6 进度按完成数量口径（TC-J-03 / TC-04）：done/total*100 四舍五入，与工时无关 */
class TaskProgressServiceTest {

    @Test
    void 三子任务完成一个_显示33() {
        // 1 完成 / 1 进行中50% / 1 未开始 -> 1÷3 = 33%
        assertEquals(33, TaskProgressService.pct(1, 3));
    }

    @Test
    void 全部完成显示100() {
        assertEquals(100, TaskProgressService.pct(3, 3));
    }

    @Test
    void 四舍五入边界() {
        // 2÷3 = 66.67 -> 67
        assertEquals(67, TaskProgressService.pct(2, 3));
        // 1÷6 = 16.67 -> 17
        assertEquals(17, TaskProgressService.pct(1, 6));
    }

    @Test
    void 无子任务显示0_避免除零() {
        assertEquals(0, TaskProgressService.pct(0, 0));
    }

    @Test
    void 部分完成不计入分子() {
        // 口径：仅 status=DONE 且 progress=100 计入；这里 done 已是筛选后的分子
        // 例如 4 个子任务只有 1 个真完成 -> 25%
        assertEquals(25, TaskProgressService.pct(1, 4));
    }
}
