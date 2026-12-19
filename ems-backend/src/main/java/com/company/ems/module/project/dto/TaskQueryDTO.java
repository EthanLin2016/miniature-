package com.company.ems.module.project.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 任务查询：支撑 6 视图的通用筛选。
 * view 取值：board/gantt/by_project/by_priority/all/calendar（仅前端区分，后端给统一筛选）。
 */
@Data
public class TaskQueryDTO {
    /** 分页上限：与分页插件 maxLimit 对齐，防止超大 pageSize 一次捞全表 */
    public static final int MAX_PAGE_SIZE = 500;

    private String view;
    private Long projectId;
    private Long parentId;
    /** 顶层任务：parentId IS NULL */
    private Boolean topLevelOnly;
    private String status;
    private List<String> statuses;
    private String taskType;
    private String priority;
    private Long assigneeId;
    private LocalDate dueFrom;
    private LocalDate dueTo;
    /** 逾期且未完成的筛选 */
    private Boolean overdueOnly;
    private String keyword;
    /** 分组依据：project/assignee/status/priority */
    private String groupBy;
    private Integer pageNum = 1;
    private Integer pageSize = 20;
}
