package com.company.ems.module.project.service;

import com.company.ems.common.BizException;
import com.company.ems.module.project.dto.ProgressVO;
import com.company.ems.module.project.mapper.TaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * A6 进度服务：按「完成数量」口径实时算，不落库、不按工时加权。
 * 父任务进度 = 已完成直接子任务数 ÷ 直接子任务总数 ×100（取整）
 * 项目进度 = 已完成顶层任务数 ÷ 顶层任务总数 ×100（取整）
 * 计数规则：仅 status=DONE 且 progress=100 计入分子。
 */
@Service
@RequiredArgsConstructor
public class TaskProgressService {
    private final TaskMapper taskMapper;

    /** 计算某任务的进度：叶子任务直接返回其填报值；父任务按子任务完成数量汇总 */
    public ProgressVO calcTaskProgress(Long taskId, boolean isLeaf, Integer leafProgress) {
        if (isLeaf) {
            return new ProgressVO("TASK", taskId, 1,
                    (leafProgress != null && leafProgress == 100) ? 1 : 0,
                    leafProgress == null ? 0 : leafProgress);
        }
        Map<String, Object> row = taskMapper.countChildrenProgress(taskId);
        return build("TASK", taskId, row);
    }

    /** 计算项目进度：按顶层任务完成数量汇总 */
    public ProgressVO calcProjectProgress(Long projectId) {
        Map<String, Object> row = taskMapper.countTopLevelProgress(projectId);
        return build("PROJECT", projectId, row);
    }

    private ProgressVO build(String type, Long id, Map<String, Object> row) {
        int total = toInt(row == null ? null : row.get("total"));
        int done = toInt(row == null ? null : row.get("done"));
        return new ProgressVO(type, id, total, done, pct(done, total));
    }

    /** A6 进度取整口径：done/total*100 四舍五入；total=0 时为 0。供单测直接验证。 */
    public static int pct(int done, int total) {
        return total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
    }

    private int toInt(Object o) {
        if (o == null) return 0;
        return ((Number) o).intValue();
    }

    /** 供状态流转时判断：把任务置为 DONE 必须 progress=100 */
    public void assertDoneConsistent(Integer progress) {
        if (progress == null || progress != 100) {
            throw new BizException("任务标记为已完成时，进度必须为100%");
        }
    }
}
