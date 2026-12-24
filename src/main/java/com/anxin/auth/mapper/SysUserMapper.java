package com.anxin.auth.mapper;

import com.anxin.auth.domain.SysUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 系统用户 Mapper。
 */
@Mapper
public interface SysUserMapper {

    /**
     * 按登录账号查询未删用户。
     *
     * @param userName 登录账号
     * @return 用户行，不存在返回 null
     */
    SysUser selectByUserName(@Param("userName") String userName);

    /**
     * 按邮箱查询未删用户。
     *
     * @param email 邮箱（建议已规范化）
     * @return 用户行，不存在返回 null
     */
    SysUser selectByEmail(@Param("email") String email);

    /**
     * 按主键查询用户。
     *
     * @param id 用户 ID
     * @return 用户行，不存在返回 null
     */
    SysUser selectById(@Param("id") String id);

    /**
     * 未删用户列表（配合 PageHelper；不含 password 列）。
     *
     * @return 用户列表
     */
    List<SysUser> selectList();

    /**
     * 插入新用户。
     *
     * @param row 用户实体
     * @return 影响行数
     */
    int insert(SysUser row);

    /**
     * 更新启停状态。
     *
     * @param id       用户 ID
     * @param status   0=正常 1=停用
     * @param updateBy 操作人
     * @return 影响行数
     */
    int updateStatus(@Param("id") String id, @Param("status") String status, @Param("updateBy") String updateBy);

    /**
     * 更新密码哈希。
     *
     * @param id       用户 ID
     * @param password BCrypt 哈希
     * @param updateBy 操作人
     * @return 影响行数
     */
    int updatePassword(@Param("id") String id, @Param("password") String password, @Param("updateBy") String updateBy);

    /**
     * 更新邮箱。
     *
     * @param id       用户 ID
     * @param email    新邮箱
     * @param updateBy 操作人
     * @return 影响行数
     */
    int updateEmail(@Param("id") String id, @Param("email") String email, @Param("updateBy") String updateBy);

    /**
     * 软删除（del_flag=1）。
     *
     * @param id       用户 ID
     * @param updateBy 操作人
     * @return 影响行数
     */
    int softDelete(@Param("id") String id, @Param("updateBy") String updateBy);

    /**
     * 更新最后登录 IP / 时间。
     *
     * @param id        用户 ID
     * @param loginIp   登录 IP
     * @param loginDate 登录时间
     * @return 影响行数
     */
    int updateLoginInfo(@Param("id") String id,
                        @Param("loginIp") String loginIp,
                        @Param("loginDate") java.util.Date loginDate);
}
