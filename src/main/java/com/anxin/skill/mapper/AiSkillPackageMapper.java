package com.anxin.skill.mapper;

import com.anxin.skill.domain.AiSkillPackage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 技能包元数据 Mapper（ai_skill_package）。
 */
@Mapper
public interface AiSkillPackageMapper {

    /**
     * 查询技能包，可按 status、source 可选过滤（空则不过滤该条件）。
     */
    List<AiSkillPackage> selectAll(@Param("status") String status, @Param("source") String source);

    /**
     * 查询指定用户创建的技能（source=user）。
     */
    List<AiSkillPackage> selectByCreateBy(@Param("createBy") String createBy);

    /**
     * 按技能名 + 归属用户查询（内置技能 create_by=1）。
     */
    AiSkillPackage selectByNameAndCreateBy(@Param("skillName") String skillName,
                                           @Param("createBy") String createBy);

    /**
     * 按技能名解析当前用户可见包：优先用户自建，否则内置（create_by=系统占位）。
     */
    AiSkillPackage selectVisibleByName(@Param("skillName") String skillName,
                                       @Param("userId") String userId);

    /**
     * 批量：按技能名列表解析当前用户可见包（同一可见规则；可能同名返回 user+system 多行，调用方取 user 优先）。
     *
     * @param skillNames 技能名列表，空则返回空列表
     * @param userId     当前用户
     */
    List<AiSkillPackage> selectVisibleByNames(@Param("skillNames") List<String> skillNames,
                                              @Param("userId") String userId);

    /**
     * 插入新技能包记录。
     */
    int insert(AiSkillPackage row);

    /**
     * 按技能名 + 归属用户更新元数据。
     */
    int updateByNameAndCreateBy(AiSkillPackage row);

    /**
     * 按技能名 + 归属用户物理删除。
     */
    int deleteByNameAndCreateBy(@Param("skillName") String skillName, @Param("createBy") String createBy);
}
