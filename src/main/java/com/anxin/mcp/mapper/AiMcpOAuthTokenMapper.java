package com.anxin.mcp.mapper;

import com.anxin.mcp.domain.AiMcpOAuthToken;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * MCP OAuth token 表。
 */
@Mapper
public interface AiMcpOAuthTokenMapper {

    AiMcpOAuthToken selectActive(@Param("userId") String userId, @Param("serverId") String serverId);

    int upsert(AiMcpOAuthToken row);

    int softDelete(@Param("userId") String userId,
                   @Param("serverId") String serverId,
                   @Param("updateBy") String updateBy);
}
