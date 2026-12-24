package com.anxin.employee.mapper;

import com.anxin.employee.domain.AiPromptSegment;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Prompt 片段 Mapper。
 */
public interface AiPromptSegmentMapper {

    /**
     * 按 code 列表批量查询未删除的 Prompt 片段。
     */
    List<AiPromptSegment> selectByCodes(@Param("codes") List<String> codes);
}
