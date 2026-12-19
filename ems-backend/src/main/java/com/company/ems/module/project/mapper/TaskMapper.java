package com.company.ems.module.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.ems.module.project.entity.Task;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {

    /**
     * A8 防循环引用：从候选父任务向上找祖先，若结果包含待改任务 id 则成环。
     * 返回命中数，>0 表示会成环，拒绝。
     *
     * @param candidateParentId 候选父任务
     * @param taskId            待改任务（不能成为自己祖先的子节点）
     */
    int countAncestorHit(@Param("candidateParentId") Long candidateParentId,
                         @Param("taskId") Long taskId);

    /**
     * A6 进度汇总：统计某父任务下【直接子任务】的总数与已完成数。
     * 已完成判定：status='DONE' AND progress=100。
     */
    Map<String, Object> countChildrenProgress(@Param("parentId") Long parentId);

    /** 项目进度：统计项目下顶层任务（parent_id IS NULL）总数与已完成数 */
    Map<String, Object> countTopLevelProgress(@Param("projectId") Long projectId);
}
