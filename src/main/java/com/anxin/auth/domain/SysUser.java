package com.anxin.auth.domain;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.Date;

/**
 * 系统用户（sys_user）。
 * <p>
 * 密码字段 {@link #password} 仅存 BCrypt 哈希，序列化忽略；超管判定用 id=1，不用 user_type 当权限。
 * {@link #superAdmin} 为非表字段，仅列表等对外展示时填充。
 */
public class SysUser {

    private String id;
    private String userName;
    private String nickName;
    private String userType;
    private String email;
    private String phonenumber;
    private String avatar;
    /** BCrypt 哈希，非明文；禁止出网 */
    @JsonIgnore
    private String password;
    /** 0=正常 1=停用 */
    private String status;
    private String remark;
    private String loginIp;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date loginDate;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date updateTime;
    /** 0=正常 1=删除 */
    private String delFlag;
    /** 非表字段：是否超级管理员（列表组装时写入） */
    private Boolean superAdmin;

    /** @return 用户主键 */
    public String getId() {
        return id;
    }

    /** @param id 用户主键 */
    public void setId(String id) {
        this.id = id;
    }

    /** @return 登录账号 */
    public String getUserName() {
        return userName;
    }

    /** @param userName 登录账号 */
    public void setUserName(String userName) {
        this.userName = userName;
    }

    /** @return 昵称 */
    public String getNickName() {
        return nickName;
    }

    /** @param nickName 昵称 */
    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    /** @return 用户类型（业务字段，不作权限判定） */
    public String getUserType() {
        return userType;
    }

    /** @param userType 用户类型 */
    public void setUserType(String userType) {
        this.userType = userType;
    }

    /** @return 邮箱 */
    public String getEmail() {
        return email;
    }

    /** @param email 邮箱 */
    public void setEmail(String email) {
        this.email = email;
    }

    /** @return 手机号 */
    public String getPhonenumber() {
        return phonenumber;
    }

    /** @param phonenumber 手机号 */
    public void setPhonenumber(String phonenumber) {
        this.phonenumber = phonenumber;
    }

    /** @return 头像 */
    public String getAvatar() {
        return avatar;
    }

    /** @param avatar 头像 */
    public void setAvatar(String avatar) {
        this.avatar = avatar;
    }

    /** @return BCrypt 密码哈希（不序列化） */
    public String getPassword() {
        return password;
    }

    /** @param password BCrypt 密码哈希 */
    public void setPassword(String password) {
        this.password = password;
    }

    /** @return 状态：0=正常 1=停用 */
    public String getStatus() {
        return status;
    }

    /** @param status 状态：0=正常 1=停用 */
    public void setStatus(String status) {
        this.status = status;
    }

    /** @return 备注 */
    public String getRemark() {
        return remark;
    }

    /** @param remark 备注 */
    public void setRemark(String remark) {
        this.remark = remark;
    }

    /** @return 最后登录 IP */
    public String getLoginIp() {
        return loginIp;
    }

    /** @param loginIp 最后登录 IP */
    public void setLoginIp(String loginIp) {
        this.loginIp = loginIp;
    }

    /** @return 最后登录时间 */
    public Date getLoginDate() {
        return loginDate;
    }

    /** @param loginDate 最后登录时间 */
    public void setLoginDate(Date loginDate) {
        this.loginDate = loginDate;
    }

    /** @return 创建人 */
    public String getCreateBy() {
        return createBy;
    }

    /** @param createBy 创建人 */
    public void setCreateBy(String createBy) {
        this.createBy = createBy;
    }

    /** @return 创建时间 */
    public Date getCreateTime() {
        return createTime;
    }

    /** @param createTime 创建时间 */
    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    /** @return 更新人 */
    public String getUpdateBy() {
        return updateBy;
    }

    /** @param updateBy 更新人 */
    public void setUpdateBy(String updateBy) {
        this.updateBy = updateBy;
    }

    /** @return 更新时间 */
    public Date getUpdateTime() {
        return updateTime;
    }

    /** @param updateTime 更新时间 */
    public void setUpdateTime(Date updateTime) {
        this.updateTime = updateTime;
    }

    /** @return 删除标记：0=正常 1=删除 */
    public String getDelFlag() {
        return delFlag;
    }

    /** @param delFlag 删除标记：0=正常 1=删除 */
    public void setDelFlag(String delFlag) {
        this.delFlag = delFlag;
    }

    /** @return 是否超级管理员（非表字段） */
    public Boolean getSuperAdmin() {
        return superAdmin;
    }

    /** @param superAdmin 是否超级管理员 */
    public void setSuperAdmin(Boolean superAdmin) {
        this.superAdmin = superAdmin;
    }

    /** 是否停用（status=1）；仅供服务端逻辑，不序列化 */
    @JsonIgnore
    public boolean isDisabled() {
        return "1".equals(status);
    }

    /** 是否已软删（del_flag=1）；仅供服务端逻辑，不序列化 */
    @JsonIgnore
    public boolean isDeleted() {
        return "1".equals(delFlag);
    }
}
