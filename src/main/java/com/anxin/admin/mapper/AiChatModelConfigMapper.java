package com.anxin.admin.mapper;

import com.anxin.admin.domain.AiChatModelConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 聊天模型配置 Mapper。
 */
@Mapper
public interface AiChatModelConfigMapper {

    /**
     * 未删除列表；status 可选过滤。
     */
    List<AiChatModelConfig> selectList(@Param("status") String status);

    /**
     * 按主键查未删除记录。
     */
    AiChatModelConfig selectById(@Param("id") String id);

    /**
     * 按模型名查未删除记录。
     */
    AiChatModelConfig selectActiveByName(@Param("name") String name);

    /**
     * 插入。
     */
    int insert(AiChatModelConfig row);

    /**
     * 按主键更新。
     */
    int updateById(AiChatModelConfig row);

    /**
     * 软删。
     */
    int softDeleteById(@Param("id") String id, @Param("updateBy") String updateBy);

    /**
     * 软删前释放唯一键：将已删同名记录改名。
     */
    int renameDeletedConflict(@Param("name") String name, @Param("newName") String newName);
}
