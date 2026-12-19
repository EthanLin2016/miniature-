package com.company.ems.module.project.dto;

import lombok.Data;

/** 改父任务请求（A8：服务端强制防环校验） */
@Data
public class MoveParentDTO {
    /** 新父任务 id，null 表示提升为顶层 */
    private Long parentId;
}
