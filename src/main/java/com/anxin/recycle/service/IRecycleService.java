package com.anxin.recycle.service;

import com.anxin.recycle.domain.vo.RecycleItemVO;

import java.util.List;

/**
 * 回收站：基于原表 del_flag 视图，不建独立回收站表。
 */
public interface IRecycleService {

    /**
     * 当前用户回收站列表（已删项目 + 可单独列出的已删文件根）。
     */
    List<RecycleItemVO> list();

    /**
     * 恢复一条。优先 id+type；兼容仅传 name / id。
     *
     * @param id   项目 project_id 或文件节点 id
     * @param type project / file，可空
     * @param name 展示名或 id 兜底，可空
     */
    void restore(String id, String type, String name);

    /**
     * 单条永久删除。
     *
     * @param id   项目 project_id 或文件节点 id
     * @param type project / file，可空
     * @param name 展示名或 id 兜底，可空
     */
    void deletePermanent(String id, String type, String name);

    /**
     * 清空当前用户回收站。
     */
    void empty();
}
