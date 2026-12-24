package com.anxin.skill.mapper;

import com.anxin.skill.domain.AiUserSkill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 用户技能关联 Mapper（ai_user_skill）。
 */
@Mapper
public interface AiUserSkillMapper {

    /**
     * 查询用户当前有效的已添加技能。
     */
    List<AiUserSkill> selectActiveByUserId(@Param("userId") String userId);

    /**
     * 查询用户对某技能的关联记录（含已软删）。
     */
    AiUserSkill selectByUserAndName(@Param("userId") String userId, @Param("skillName") String skillName);

    /**
     * 新增用户技能关联。
     */
    int insert(AiUserSkill row);

    /**
     * 更新软删标记（移除/恢复添加）。
     */
    int updateDelFlag(@Param("id") String id,
                      @Param("delFlag") String delFlag,
                      @Param("updateBy") String updateBy);
}
