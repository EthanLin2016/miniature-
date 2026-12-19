package com.company.ems.module.project.controller;

import com.company.ems.common.R;
import com.company.ems.module.project.dto.ProjectCreateDTO;
import com.company.ems.module.project.dto.ProgressVO;
import com.company.ems.module.project.entity.Project;
import com.company.ems.module.project.service.ProjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 项目接口 /api/v1/projects */
@RestController
@RequestMapping("/api/v1/projects")
@RequiredArgsConstructor
public class ProjectController {
    private final ProjectService projectService;

    @GetMapping
    public R<Object> list(@RequestParam(required = false) Integer pageNum,
                          @RequestParam(required = false) Integer pageSize,
                          @RequestParam(required = false) String status,
                          @RequestParam(required = false) String keyword) {
        return R.ok(projectService.list(pageNum, pageSize, status, keyword));
    }

    @GetMapping("/{id}")
    public R<Project> get(@PathVariable Long id) {
        return R.ok(projectService.getById(id));
    }

    @PostMapping
    public R<Project> create(@Valid @RequestBody ProjectCreateDTO dto) {
        return R.ok(projectService.create(dto));
    }

    /** 项目进度：按顶层任务完成数量实时算 */
    @GetMapping("/{id}/progress")
    public R<ProgressVO> progress(@PathVariable Long id) {
        return R.ok(projectService.progress(id));
    }
}
