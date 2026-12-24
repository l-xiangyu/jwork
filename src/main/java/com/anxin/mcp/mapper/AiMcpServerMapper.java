package com.anxin.mcp.mapper;

import com.anxin.mcp.domain.AiMcpServer;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * MCP 服务器配置 Mapper，操作表 {@code ai_mcp_server}。
 */
@Mapper
public interface AiMcpServerMapper {

    /**
     * 可见列表：内置全部 + 指定用户自建（未删除）。
     *
     * @param userId 当前用户 ID
     * @return 配置列表
     */
    List<AiMcpServer> selectVisible(@Param("userId") String userId);

    /**
     * 按 name + source + create_by 查未删除记录。
     */
    AiMcpServer selectActiveByNameSourceOwner(@Param("name") String name,
                                             @Param("source") String source,
                                             @Param("createBy") String createBy);

    /**
     * 按 name + source 查未删除记录（内置不依赖 create_by）。
     */
    AiMcpServer selectActiveByNameAndSource(@Param("name") String name,
                                            @Param("source") String source);

    /**
     * 在可见范围内按 name 查找：优先用户自建，其次内置。
     */
    AiMcpServer selectVisibleByName(@Param("name") String name, @Param("userId") String userId);

    /**
     * 插入一条配置。
     */
    int insert(AiMcpServer row);

    /**
     * 按主键更新可变字段。
     */
    int updateById(AiMcpServer row);

    /**
     * 软删除。
     */
    int softDeleteById(@Param("id") String id, @Param("updateBy") String updateBy);

    /**
     * 软删前：若已存在同名同 source 同 create_by 的 del_flag=1 记录，改名释放唯一键。
     */
    int renameDeletedConflict(@Param("name") String name,
                              @Param("source") String source,
                              @Param("createBy") String createBy,
                              @Param("newName") String newName);
}
