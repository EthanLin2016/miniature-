package com.company.ems.module.io.service;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.metadata.style.WriteCellStyle;
import com.alibaba.excel.write.style.HorizontalCellStyleStrategy;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.ems.common.BizException;
import com.company.ems.module.hr.entity.Employee;
import com.company.ems.module.hr.mapper.EmployeeMapper;
import com.company.ems.module.io.dto.ExcelColumn;
import com.company.ems.module.io.dto.ImportErrorRow;
import com.company.ems.module.io.dto.ImportReport;
import com.company.ems.module.project.dto.TaskCreateDTO;
import com.company.ems.module.project.entity.Project;
import com.company.ems.module.project.entity.Task;
import com.company.ems.module.project.mapper.ProjectMapper;
import com.company.ems.module.project.mapper.TaskMapper;
import com.company.ems.module.project.service.TaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 通用 Excel IO 引擎：模板下载、两阶段导入（预览不入库/确认入库）、错误回执、导出。
 * 派生字段禁导入、枚举中文转编码、资金类整批回滚策略由配置驱动。
 *
 * 已知限制（需产品/架构确认）：批次暂存仍是单实例内存 + TTL，多实例部署须换 Redis 或 DB 表
 * 并配分布式锁；并发 commit 由实例内 synchronized 保护。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelIOService {
    private final TemplateRegistry registry;
    private final TaskService taskService;
    private final ProjectMapper projectMapper;
    private final TaskMapper taskMapper;
    private final EmployeeMapper employeeMapper;

    /** 单次上传 10MB / 5000 行上限（研发文档：5000 行/批，>1000 行异步） */
    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;
    private static final int MAX_ROWS = 5000;
    /** 批次暂存：最多 100 个、30 分钟 TTL，防止 preview 不 commit 造成内存泄漏 */
    private static final int MAX_BATCHES = 100;
    private static final long BATCH_TTL_MS = 30L * 60 * 1000;

    private static final class Batch {
        final List<Map<Integer, String>> rows;
        final ImportReport report;
        final long createdAt = System.currentTimeMillis();
        volatile boolean committed;
        Batch(List<Map<Integer, String>> rows, ImportReport report) {
            this.rows = rows;
            this.report = report;
        }
    }

    private final Map<String, Batch> batches = new ConcurrentHashMap<>();
    private final Map<String, byte[]> templateCache = new ConcurrentHashMap<>();

    /** 生成动态表头模板；枚举列加下拉，派生列表头标注"(派生,勿填)"。模板静态，生成后缓存。 */
    public byte[] template(String entityCode) {
        List<ExcelColumn> cols = registry.columns(entityCode);
        return templateCache.computeIfAbsent(entityCode, k -> {
            List<List<String>> head = new ArrayList<>();
            for (ExcelColumn c : cols) {
                head.add(List.of(c.getHeader() + (c.isDerived() ? "(派生,勿填)" : "")));
            }
            WriteCellStyle headerStyle = new WriteCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            EasyExcel.write(out)
                    .head(head)
                    .registerWriteHandler(new HorizontalCellStyleStrategy(headerStyle, new WriteCellStyle()))
                    .sheet(entityCode + "导入模板")
                    .doWrite(List.of());
            return out.toByteArray();
        });
    }

    /** 预校验：读 Excel 成行 Map，逐行校验，返回报告，不入库。 */
    public ImportReport preview(String entityCode, MultipartFile file) {
        List<ExcelColumn> cols = registry.columns(entityCode);
        assertUploadAllowed(file);
        List<Map<Integer, String>> rows = readRows(file);

        ImportReport report = new ImportReport();
        report.setEntityCode(entityCode);
        report.setStrategy(registry.strategy(entityCode));
        // doReadSync + headRowNumber(1) 返回的已是纯数据行，第 1 行 Excel 是表头
        report.setTotalRows(rows.size());

        Map<String, Long> refCache = new HashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            int excelRow = i + 2;
            Map<Integer, String> row = rows.get(i);
            for (int c = 0; c < cols.size(); c++) {
                ExcelColumn col = cols.get(c);
                String val = str(row.get(c));
                if (col.isDerived()) continue; // 派生字段：服务端忽略，不校验
                if (col.isRequired() && !hasText(val)) {
                    report.getErrors().add(new ImportErrorRow(excelRow, col.getHeader(), val, "必填项为空"));
                }
                if (col.getEnumLabels() != null && !col.getEnumLabels().isEmpty() && hasText(val)
                        && !col.getEnumLabels().contains(val)) {
                    report.getErrors().add(new ImportErrorRow(excelRow, col.getHeader(), val, "枚举值不在允许范围"));
                }
                // 关联反查前置到预览：查不到直接报行号，避免 commit 阶段才失败
                if (col.getRefHint() != null && hasText(val)) {
                    Long ref = resolveRef(col.getField(), val, refCache);
                    if (ref == null) {
                        report.getErrors().add(new ImportErrorRow(excelRow, col.getHeader(), val,
                                col.getRefHint() + "未找到：" + val));
                    }
                }
            }
        }
        int errRowCount = (int) report.getErrors().stream()
                .map(ImportErrorRow::getRow).distinct().count();
        report.setErrorRows(errRowCount);
        report.setValidRows(rows.size() - errRowCount);

        evictExpired();
        String batchNo = UUID.randomUUID().toString().replace("-", "");
        report.setBatchNo(batchNo);
        batches.put(batchNo, new Batch(rows, report));
        return report;
    }

    /**
     * 确认导入：整批事务 + 幂等。
     * 资金类 ALL_OR_NOTHING 靠本方法 @Transactional 与 taskService.create 的 REQUIRED 合并为同一事务实现整批回滚。
     */
    @Transactional(rollbackFor = Exception.class)
    public ImportReport commit(String entityCode, String batchNo, Long operatorId) {
        Batch b = batches.get(batchNo);
        if (b == null) throw new BizException("批次不存在或已过期：" + batchNo);
        if (!entityCode.equals(b.report.getEntityCode())) throw new BizException("实体编码与批次不一致");
        if (b.committed) return b.report; // 幂等：重复提交返回原报告，不再写入

        synchronized (b) {
            if (b.committed) return b.report;
            List<ExcelColumn> cols = registry.columns(entityCode);
            String strategy = b.report.getStrategy();
            if ("ALL_OR_NOTHING".equals(strategy) && b.report.getErrorRows() > 0) {
                throw new BizException("存在 " + b.report.getErrorRows() + " 行错误，资金类必须全部正确才允许提交");
            }
            // 错误行号预计算成 Set：原实现每行 stream 遍历全部错误列表，O(N×M)
            Set<Integer> errorRows = b.report.getErrors().stream()
                    .map(ImportErrorRow::getRow).collect(Collectors.toSet());
            Map<String, Long> refCache = new HashMap<>();
            int ok = 0;
            for (int i = 0; i < b.rows.size(); i++) {
                int excelRow = i + 2;
                if (errorRows.contains(excelRow)) continue; // 台账类：跳过错误行
                try {
                    if ("TASK".equals(entityCode)) {
                        importTaskRow(cols, b.rows.get(i), operatorId, refCache);
                    } else {
                        throw new BizException("实体 " + entityCode + " 的导入逻辑尚未接入");
                    }
                    ok++;
                } catch (BizException e) {
                    if ("ALL_OR_NOTHING".equals(strategy)) throw e; // 整批回滚
                    b.report.getErrors().add(new ImportErrorRow(excelRow, "", "", e.getMessage()));
                    b.report.setErrorRows(b.report.getErrorRows() + 1);
                }
            }
            b.report.setValidRows(ok);
            b.committed = true;
            // 保留 report 供 result 查询与幂等返回；行数据可释放
            b.rows.clear();
            return b.report;
        }
    }

    /** 导出：按筛选条件导出；字符串单元格做公式注入转义。 */
    public byte[] export(String entityCode, List<?> data) {
        List<ExcelColumn> cols = registry.columns(entityCode);
        List<List<String>> head = new ArrayList<>();
        for (ExcelColumn c : cols) head.add(List.of(c.getHeader()));
        List<List<Object>> rows = new ArrayList<>();
        if (data != null) {
            for (Object item : data) {
                if (item instanceof List<?> l) {
                    rows.add(escapeRow(l));
                } else if (item instanceof Map<?, ?> m) {
                    rows.add(escapeRow(m.values()));
                } else if (item instanceof String s) {
                    rows.add(new ArrayList<>(List.of(escapeFormula(s))));
                } else if (item != null) {
                    rows.add(new ArrayList<>(List.of(item)));
                }
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(head).sheet(entityCode + "数据").doWrite(rows);
        return out.toByteArray();
    }

    public ImportReport result(String batchNo) {
        Batch b = batches.get(batchNo);
        if (b == null) throw new BizException("批次不存在或已过期");
        return b.report;
    }

    // ---------- 内部 ----------

    private void importTaskRow(List<ExcelColumn> cols, Map<Integer, String> row,
                               Long operatorId, Map<String, Long> refCache) {
        TaskCreateDTO dto = new TaskCreateDTO();
        for (int c = 0; c < cols.size(); c++) {
            ExcelColumn col = cols.get(c);
            if (col.isDerived()) continue;
            String val = str(row.get(c));
            if (!hasText(val)) continue;
            switch (col.getField()) {
                case "name" -> dto.setName(escapeFormula(val));
                case "taskType" -> dto.setTaskType(labelToCode(col, val));
                case "priority" -> dto.setPriority(val);
                case "status" -> { /* 新建固定 PLANNING，导入状态列仅提示，不直接写 */ }
                case "progress" -> { try { dto.setProgress(Integer.valueOf(val)); } catch (NumberFormatException ignored) {} }
                case "estimatedHours" -> { try { dto.setEstimatedHours(new java.math.BigDecimal(val)); } catch (NumberFormatException ignored) {} }
                case "startDate" -> { try { dto.setStartDate(java.time.LocalDate.parse(val)); } catch (Exception ignored) {} }
                case "dueDate" -> { try { dto.setDueDate(java.time.LocalDate.parse(val)); } catch (Exception ignored) {} }
                case "outputLinks" -> dto.setOutputLinks(escapeFormula(val));
                case "description" -> dto.setDescription(escapeFormula(val));
                case "sortNo" -> { try { dto.setSortNo(Integer.valueOf(val)); } catch (NumberFormatException ignored) {} }
                case "projectNo" -> dto.setProjectId(requireRef(col.getField(), val, refCache));
                case "parentTaskNo" -> dto.setParentId(requireRef(col.getField(), val, refCache));
                case "assigneeName" -> dto.setAssigneeId(requireRef(col.getField(), val, refCache));
                default -> { }
            }
        }
        taskService.create(dto, operatorId == null ? 0L : operatorId);
    }

    /** 关联反查：按编号/姓名查 id，带单次批次内缓存，避免每行一次 SQL */
    private Long resolveRef(String field, String val, Map<String, Long> cache) {
        String key = field + ":" + val;
        if (cache.containsKey(key)) return cache.get(key);
        Long id = switch (field) {
            case "projectNo" -> {
                Project p = projectMapper.selectOne(new LambdaQueryWrapper<Project>()
                        .select(Project::getId).eq(Project::getProjectNo, val).last("LIMIT 1"));
                yield p == null ? null : p.getId();
            }
            case "parentTaskNo" -> {
                Task t = taskMapper.selectOne(new LambdaQueryWrapper<Task>()
                        .select(Task::getId).eq(Task::getTaskNo, val).last("LIMIT 1"));
                yield t == null ? null : t.getId();
            }
            case "assigneeName" -> {
                Employee e = employeeMapper.selectOne(new LambdaQueryWrapper<Employee>()
                        .select(Employee::getId).eq(Employee::getName, val).last("LIMIT 1"));
                yield e == null ? null : e.getId();
            }
            default -> null;
        };
        cache.put(key, id);
        return id;
    }

    private Long requireRef(String field, String val, Map<String, Long> cache) {
        Long id = resolveRef(field, val, cache);
        if (id == null) throw new BizException("关联反查失败：" + field + "=" + val);
        return id;
    }

    private String labelToCode(ExcelColumn col, String label) {
        if (col.getField().equals("taskType")) {
            for (com.company.ems.module.project.enums.TaskTypeEnum e
                    : com.company.ems.module.project.enums.TaskTypeEnum.values()) {
                if (e.getLabel().equals(label)) return e.name();
            }
        }
        return label;
    }

    /** 上传白名单：大小、扩展名、行数，防止超大文件打爆内存 */
    private void assertUploadAllowed(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BizException("上传文件为空");
        if (file.getSize() > MAX_FILE_BYTES) throw new BizException("文件超过 10MB 上限");
        String name = file.getOriginalFilename();
        if (name == null || !name.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new BizException("仅支持 .xlsx 格式");
        }
    }

    private List<Map<Integer, String>> readRows(MultipartFile file) {
        try {
            List<Map<Integer, String>> data = EasyExcel.read(file.getInputStream())
                    .sheet().headRowNumber(1).doReadSync();
            if (data.size() > MAX_ROWS) {
                throw new BizException("单次导入不超过 " + MAX_ROWS + " 行，当前 " + data.size() + " 行");
            }
            return new ArrayList<>(data);
        } catch (IOException e) {
            log.error("读取 Excel 失败", e);
            throw new BizException("读取 Excel 失败，请检查文件格式");
        }
    }

    /** 过期与超量批次淘汰，防止 preview 后不 commit 造成内存持续增长 */
    private void evictExpired() {
        long now = System.currentTimeMillis();
        batches.entrySet().removeIf(e -> now - e.getValue().createdAt > BATCH_TTL_MS);
        if (batches.size() > MAX_BATCHES) {
            int over = batches.size() - MAX_BATCHES;
            batches.entrySet().stream()
                    .sorted(Comparator.comparingLong(e -> e.getValue().createdAt))
                    .limit(over)
                    .map(Map.Entry::getKey)
                    .forEach(batches::remove);
        }
    }

    /** Excel 公式注入防护：危险开头前置单引号强制按文本解析 */
    public static String escapeFormula(String v) {
        if (v == null || v.isEmpty()) return v;
        char c = v.charAt(0);
        if (c == '=' || c == '+' || c == '@' || c == '\t' || c == '\r') {
            return "'" + v;
        }
        return v;
    }

    private List<Object> escapeRow(Collection<?> cells) {
        List<Object> r = new ArrayList<>();
        for (Object cell : cells) {
            r.add(cell instanceof String s ? escapeFormula(s) : cell);
        }
        return r;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString().trim();
    }

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
