package com.company.ems.module.project.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.company.ems.common.R;
import com.company.ems.module.project.dto.*;
import com.company.ems.module.project.entity.Task;
import com.company.ems.module.project.service.TaskService;
import com.company.ems.security.CurrentOperator;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 任务接口 /api/v1/tasks */
@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {
    private final TaskService taskService;
    private final CurrentOperator currentOperator;

    /** 6 视图统一查询，支持分页 */
    @GetMapping
    public R<IPage<Task>> list(TaskQueryDTO q) {
        return R.ok(taskService.page(q));
    }

    /** 看板视图：按状态分组 */
    @GetMapping("/board")
    public R<Map<String, List<Task>>> board(TaskQueryDTO q) {
        return R.ok(taskService.groupByStatus(q));
    }

    @GetMapping("/{id}")
    public R<Task> detail(@PathVariable Long id) {
        return R.ok(taskService.detail(id));
    }

    @PostMapping
    public R<Task> create(@Valid @RequestBody TaskCreateDTO dto) {
        return R.ok(taskService.create(dto, currentOperator.id()));
    }

    @PutMapping("/{id}")
    public R<Task> update(@PathVariable Long id, @Valid @RequestBody TaskCreateDTO dto) {
        return R.ok(taskService.update(id, dto));
    }

    /** 状态流转（取消/重开需审批） */
    @PostMapping("/{id}/transition")
    public R<Task> transition(@PathVariable Long id, @Valid @RequestBody TransitionDTO dto) {
        return R.ok(taskService.transition(id, dto));
    }

    /** 改父任务（服务端防环） */
    @PutMapping("/{id}/move")
    public R<Task> move(@PathVariable Long id, @Valid @RequestBody MoveParentDTO dto) {
        return R.ok(taskService.moveParent(id, dto));
    }

    /** 叶子任务填报进度 */
    @PutMapping("/{id}/progress")
    public R<ProgressVO> fillProgress(@PathVariable Long id, @Valid @RequestBody ProgressDTO dto) {
        return R.ok(taskService.fillProgress(id, dto));
    }

    /** 任务派生进度（父任务按子任务汇总） */
    @GetMapping("/{id}/progress")
    public R<ProgressVO> progress(@PathVariable Long id) {
        return R.ok(taskService.taskProgress(id));
    }
}
