package com.company.ems.module.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.ems.common.BizException;
import com.company.ems.module.project.dto.ProjectCreateDTO;
import com.company.ems.module.project.dto.ProgressVO;
import com.company.ems.module.project.entity.Project;
import com.company.ems.module.project.enums.ProjectStatusEnum;
import com.company.ems.module.project.mapper.ProjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/** 项目服务：CRUD + 项目进度（委托 TaskProgressService） */
@Service
@RequiredArgsConstructor
public class ProjectService {
    private final ProjectMapper projectMapper;
    private final TaskProgressService progressService;

    public Object list(Integer pageNum, Integer pageSize, String status, String keyword) {
        int pn = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int ps = (pageSize == null || pageSize < 1) ? 20
                : Math.min(pageSize, com.company.ems.module.project.dto.TaskQueryDTO.MAX_PAGE_SIZE);
        Page<Project> page = new Page<>(pn, ps);
        LambdaQueryWrapper<Project> w = new LambdaQueryWrapper<>();
        w.eq(StringUtils.hasText(status), Project::getStatus, status);
        w.and(StringUtils.hasText(keyword), k -> k
                .like(Project::getName, keyword).or().like(Project::getProjectNo, keyword));
        w.orderByDesc(Project::getUpdatedAt);
        return projectMapper.selectPage(page, w);
    }

    public Project getById(Long id) {
        Project p = projectMapper.selectById(id);
        if (p == null) throw new BizException("项目不存在");
        return p;
    }

    public Project create(ProjectCreateDTO dto) {
        if (!ProjectStatusEnum.contains(dto.getStatus() == null ? "PLANNING" : dto.getStatus())) {
            throw new BizException("项目状态取值非法");
        }
        // 编号唯一校验（DB 也有唯一索引，前置校验给友好提示）
        Long c = projectMapper.selectCount(new LambdaQueryWrapper<Project>().eq(Project::getProjectNo, dto.getProjectNo()));
        if (c != null && c > 0) throw new BizException("项目编号已存在：" + dto.getProjectNo());

        Project p = new Project();
        p.setProjectNo(dto.getProjectNo());
        p.setName(dto.getName());
        p.setCustomerId(dto.getCustomerId());
        p.setSalesOrderId(dto.getSalesOrderId());
        p.setManagerId(dto.getManagerId());
        p.setBudgetAmount(dto.getBudgetAmount());
        p.setStartDate(dto.getStartDate());
        p.setEndDate(dto.getEndDate());
        p.setProjectType(dto.getProjectType());
        p.setStatus(dto.getStatus() == null ? "PLANNING" : dto.getStatus());
        projectMapper.insert(p);
        return p;
    }

    public ProgressVO progress(Long projectId) {
        getById(projectId);
        return progressService.calcProjectProgress(projectId);
    }
}
