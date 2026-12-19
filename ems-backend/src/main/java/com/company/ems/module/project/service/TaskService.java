package com.company.ems.module.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.ems.common.BizException;
import com.company.ems.module.project.dto.*;
import com.company.ems.module.project.entity.Task;
import com.company.ems.module.project.entity.TaskStatusLog;
import com.company.ems.module.project.enums.PriorityEnum;
import com.company.ems.module.project.enums.TaskStatusEnum;
import com.company.ems.module.project.enums.TaskTypeEnum;
import com.company.ems.module.project.mapper.TaskMapper;
import com.company.ems.module.project.mapper.TaskStatusLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 任务核心服务：CRUD + 状态机 + 防环改父 + 进度填报 + 派生进度。
 * 状态流转/改父为多表写，同一事务；查询不加事务。
 */
@Service
@RequiredArgsConstructor
public class TaskService {
    private final TaskMapper taskMapper;
    private final TaskStatusLogMapper statusLogMapper;
    private final TaskProgressService progressService;

    // ---------- 查询 ----------

    public IPage<Task> page(TaskQueryDTO q) {
        // 分页规范化：null/非法值兜底 + 上限，防止 pageSize 超大一次捞全表（与分页插件 maxLimit 对齐）
        int pageNum = (q.getPageNum() == null || q.getPageNum() < 1) ? 1 : q.getPageNum();
        int pageSize = (q.getPageSize() == null || q.getPageSize() < 1)
                ? 20 : Math.min(q.getPageSize(), TaskQueryDTO.MAX_PAGE_SIZE);
        Page<Task> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Task> w = new LambdaQueryWrapper<>();
        w.eq(q.getProjectId() != null, Task::getProjectId, q.getProjectId());
        w.eq(q.getParentId() != null, Task::getParentId, q.getParentId());
        if (Boolean.TRUE.equals(q.getTopLevelOnly())) w.isNull(Task::getParentId);
        w.eq(StringUtils.hasText(q.getStatus()), Task::getStatus, q.getStatus());
        if (q.getStatuses() != null && !q.getStatuses().isEmpty()) w.in(Task::getStatus, q.getStatuses());
        w.eq(StringUtils.hasText(q.getTaskType()), Task::getTaskType, q.getTaskType());
        w.eq(StringUtils.hasText(q.getPriority()), Task::getPriority, q.getPriority());
        w.eq(q.getAssigneeId() != null, Task::getAssigneeId, q.getAssigneeId());
        w.ge(q.getDueFrom() != null, Task::getDueDate, q.getDueFrom());
        w.le(q.getDueTo() != null, Task::getDueDate, q.getDueTo());
        w.and(StringUtils.hasText(q.getKeyword()), k -> k
                .like(Task::getName, q.getKeyword()).or().like(Task::getTaskNo, q.getKeyword()));
        w.orderByDesc(Task::getUpdatedAt);
        return taskMapper.selectPage(page, w);
    }

    /**
     * 看板按状态分组：一次遍历 groupingBy（原实现 6 次 stream 过滤，O(6N)）。
     * 注意：看板本质是全量分组，受 MAX_PAGE_SIZE 上限约束；前端应分页或按项目收窄筛选，
     * 否则大项目看板数据不全——此为架构约束，需产品确认看板取数上限，不在本轮擅自放开。
     */
    public Map<String, List<Task>> groupByStatus(TaskQueryDTO q) {
        q.setPageSize(TaskQueryDTO.MAX_PAGE_SIZE);
        IPage<Task> page = page(q);
        Map<String, List<Task>> result = new java.util.LinkedHashMap<>();
        for (TaskStatusEnum s : TaskStatusEnum.values()) {
            result.put(s.name(), new java.util.ArrayList<>());
        }
        for (Task t : page.getRecords()) {
            result.computeIfAbsent(t.getStatus(), k -> new java.util.ArrayList<>()).add(t);
        }
        return result;
    }

    public Task getById(Long id) {
        Task t = taskMapper.selectById(id);
        if (t == null) throw new BizException("任务不存在");
        return t;
    }

    /** 任务详情附带实时进度（父任务/项目进度不落库） */
    public Task detail(Long id) {
        Task t = getById(id);
        boolean leaf = !hasChildren(t.getId());
        t.setProgress(progressService.calcTaskProgress(t.getId(), leaf, t.getProgress()).getProgressPct());
        return t;
    }

    // ---------- 新增 / 修改 ----------

    @Transactional(rollbackFor = Exception.class)
    public Task create(TaskCreateDTO dto, Long operatorId) {
        validateEnum(dto.getTaskType(), true, "任务类型");
        validateEnum(dto.getPriority(), false, "优先级");
        Task t = new Task();
        t.setName(dto.getName());
        t.setTaskType(dto.getTaskType());
        t.setProjectId(dto.getProjectId());
        t.setParentId(dto.getParentId());
        t.setPriority(dto.getPriority() == null ? "P2" : dto.getPriority());
        t.setAssigneeId(dto.getAssigneeId());
        t.setStartDate(dto.getStartDate());
        t.setDueDate(dto.getDueDate());
        t.setProgress(dto.getProgress() == null ? 0 : dto.getProgress());
        t.setEstimatedHours(dto.getEstimatedHours());
        t.setOutputLinks(dto.getOutputLinks());
        t.setDescription(dto.getDescription());
        t.setSortNo(dto.getSortNo() == null ? 0 : dto.getSortNo());
        t.setStatus("PLANNING");
        t.setCreatedBy(operatorId);
        t.setTaskNo(generateTaskNo());
        // 新增挂到已有父任务时也要防环（子任务不能挂到自己的后代——新增场景 taskId 尚不存在，只需校验父任务存在）
        if (dto.getParentId() != null && taskMapper.selectById(dto.getParentId()) == null) {
            throw new BizException("父任务不存在");
        }
        taskMapper.insert(t);
        return t;
    }

    @Transactional(rollbackFor = Exception.class)
    public Task update(Long id, TaskCreateDTO dto) {
        Task old = getById(id);
        validateEnum(dto.getTaskType(), true, "任务类型");
        validateEnum(dto.getPriority(), false, "优先级");
        old.setName(dto.getName());
        old.setTaskType(dto.getTaskType());
        // 优先级为可选字段，null 表示不修改，避免把已有值覆盖成 null 触发 CHECK 约束
        if (dto.getPriority() != null) old.setPriority(dto.getPriority());
        old.setAssigneeId(dto.getAssigneeId());
        old.setStartDate(dto.getStartDate());
        old.setDueDate(dto.getDueDate());
        old.setEstimatedHours(dto.getEstimatedHours());
        old.setOutputLinks(dto.getOutputLinks());
        old.setDescription(dto.getDescription());
        old.setSortNo(dto.getSortNo());
        // status/progress/actual_hours/actual_finish_date 不允许通过编辑接口改
        taskMapper.updateById(old);
        return old;
    }

    // ---------- 状态机（事务） ----------

    @Transactional(rollbackFor = Exception.class)
    public Task transition(Long id, TransitionDTO dto) {
        Task t = getById(id);
        String from = t.getStatus();
        String to = dto.getToStatus();

        if (!TaskStatusEnum.contains(to)) throw new BizException("目标状态非法");
        if (!TaskStatusEnum.canTransition(from, to)) {
            throw new BizException("不允许从「" + label(from) + "」流转到「" + label(to) + "」");
        }
        // 审批校验：取消/重开必须有审批人与原因
        if (TaskStatusEnum.needApproval(parse(from), parse(to))) {
            if (dto.getApproverId() == null || !StringUtils.hasText(dto.getReason())) {
                throw new BizException("取消/重新打开需填写审批人和原因");
            }
        }
        // 排期到未开始必须有起止时间（详细设计 2.3）
        if (TaskStatusEnum.PLANNING.name().equals(from) && TaskStatusEnum.NOT_STARTED.name().equals(to)) {
            if (t.getStartDate() == null || t.getDueDate() == null) {
                throw new BizException("排期前必须填写开始/截止时间");
            }
        }
        // 停滞必须有原因和预计恢复时间
        if (TaskStatusEnum.STALLED.name().equals(to)
                && (!StringUtils.hasText(dto.getStallReason()) || dto.getExpectedResumeDate() == null)) {
            throw new BizException("标记停滞必须填写停滞原因与预计恢复时间");
        }
        // 完成必须 progress=100 且写实际完成时间
        if (TaskStatusEnum.DONE.name().equals(to)) {
            progressService.assertDoneConsistent(t.getProgress());
        }

        // 先写日志，再更新主表，同一事务（研发文档第三节）
        TaskStatusLog log = new TaskStatusLog();
        log.setTaskId(id);
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setApproverId(dto.getApproverId());
        log.setReason(dto.getReason() != null ? dto.getReason() : dto.getStallReason());
        log.setOperatorId(dto.getOperatorId());
        log.setOperatedAt(LocalDateTime.now());
        statusLogMapper.insert(log);

        t.setStatus(to);
        if (TaskStatusEnum.DONE.name().equals(to)) t.setActualFinishDate(LocalDate.now());
        // 重开时清空实际完成时间
        if (TaskStatusEnum.DONE.name().equals(from) && TaskStatusEnum.IN_PROGRESS.name().equals(to)) {
            t.setActualFinishDate(null);
        }
        taskMapper.updateById(t); // @Version 乐观锁生效
        return t;
    }

    // ---------- 改父任务（防环，事务） ----------

    @Transactional(rollbackFor = Exception.class)
    public Task moveParent(Long id, MoveParentDTO dto) {
        Task t = getById(id);
        Long newParent = dto.getParentId();
        if (newParent != null) {
            if (newParent.equals(id)) throw new BizException("任务不能挂到自身之下");
            if (taskMapper.selectById(newParent) == null) throw new BizException("父任务不存在");
            // A8 防循环：候选父任务的祖先链若包含本任务 id，则成环
            int hit = taskMapper.countAncestorHit(newParent, id);
            if (hit > 0) throw new BizException("改父任务会形成循环引用，已拒绝");
        }
        t.setParentId(newParent);
        taskMapper.updateById(t);
        return t;
    }

    // ---------- 进度填报（仅叶子） ----------

    @Transactional(rollbackFor = Exception.class)
    public ProgressVO fillProgress(Long id, ProgressDTO dto) {
        Task t = getById(id);
        if (hasChildren(id)) throw new BizException("父任务进度由子任务汇总，不能手工填报");
        if (TaskStatusEnum.DONE.name().equals(t.getStatus()) && dto.getProgress() != 100) {
            throw new BizException("已完成任务进度不能低于100%");
        }
        t.setProgress(dto.getProgress());
        taskMapper.updateById(t);
        return progressService.calcTaskProgress(id, true, dto.getProgress());
    }

    // ---------- 派生进度查询 ----------

    public ProgressVO taskProgress(Long id) {
        Task t = getById(id);
        return progressService.calcTaskProgress(id, !hasChildren(id), t.getProgress());
    }

    public ProgressVO projectProgress(Long projectId) {
        return progressService.calcProjectProgress(projectId);
    }

    // ---------- 工具 ----------

    private boolean hasChildren(Long id) {
        Long c = taskMapper.selectCount(new LambdaQueryWrapper<Task>().eq(Task::getParentId, id));
        return c != null && c > 0;
    }

    private void validateEnum(String code, boolean required, String field) {
        if (!StringUtils.hasText(code)) {
            if (required) throw new BizException(field + "不能为空");
            return;
        }
        boolean ok = switch (field) {
            case "任务类型" -> TaskTypeEnum.contains(code);
            case "优先级" -> PriorityEnum.contains(code);
            default -> true;
        };
        if (!ok) throw new BizException(field + "取值非法：" + code);
    }

    private TaskStatusEnum parse(String code) {
        return TaskStatusEnum.valueOf(code);
    }

    private String label(String code) {
        try {
            return parse(code).getLabel();
        } catch (Exception e) {
            return code;
        }
    }

    private String generateTaskNo() {
        // 批量导入同一毫秒内会产生大量编号，纯时间戳必撞 uk_task_no；追加随机后缀保证不冲突。
        // 生产应由序列表/Redis 原子自增生成可读序号，此处保留随机后缀作为唯一性兜底。
        return "TASK-" + LocalDate.now().getYear() + "-" + System.currentTimeMillis()
                + "-" + java.util.UUID.randomUUID().toString().substring(0, 8);
    }
}
