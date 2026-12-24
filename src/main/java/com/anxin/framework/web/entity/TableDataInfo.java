package com.anxin.framework.web.entity;

import java.io.Serializable;
import java.util.List;

/**
 * 分页数据返回（若依风格）。
 * 结构：{ code, msg, rows, total }
 */
public class TableDataInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 消息状态码 */
    private int code;

    /** 消息内容 */
    private String msg;

    /** 列表数据 */
    private List<?> rows;

    /** 总记录数 */
    private long total;

    public TableDataInfo() {
    }

    public TableDataInfo(List<?> list, long total) {
        this.rows = list;
        this.total = total;
    }

    public static TableDataInfo success(List<?> rows, long total) {
        TableDataInfo info = new TableDataInfo(rows, total);
        info.setCode(200);
        info.setMsg("查询成功");
        return info;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public List<?> getRows() {
        return rows;
    }

    public void setRows(List<?> rows) {
        this.rows = rows;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }
}
