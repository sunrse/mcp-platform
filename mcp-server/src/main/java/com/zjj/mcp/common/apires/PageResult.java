package com.zjj.mcp.common.apires;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 分页查询结果。
 *
 * @author zhoucx 2026/12/05
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 满足条件的总条数 */
    private Long total;

    /** 当前页数据 */
    private List<T> list;
}
