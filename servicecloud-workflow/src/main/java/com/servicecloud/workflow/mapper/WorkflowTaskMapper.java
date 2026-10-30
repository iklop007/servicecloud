package com.servicecloud.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.servicecloud.workflow.entity.WorkflowTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface WorkflowTaskMapper extends BaseMapper<WorkflowTask> {

    /** 催办巡检: 超过阈值的待办任务 */
    @Select("""
            SELECT * FROM wf_task
            WHERE deleted = 0 AND status = 'PENDING' AND created_at < #{deadline}
            LIMIT 200
            """)
    List<WorkflowTask> selectOverdue(@Param("deadline") LocalDateTime deadline);
}
