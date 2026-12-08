package com.chua.payment.support.dto;

import java.io.Serializable;

/**
 * 库存分页查询入参。
 *
 * @param page    页码
 * @param size    每页条数
 * @param keyword 商品名称或编码关键字
 * @param status  OUT / LOW / NORMAL
 * @author CH
 * @since 4.0.0.51
 */
public record StockQueryDTO(Integer page, Integer size, String keyword, String status) implements Serializable {
    private static final long serialVersionUID = 1L;

    public int pageNum() {
        return page == null || page < 1 ? 1 : page;
    }

    public int pageSize() {
        return size == null || size < 1 ? 10 : Math.min(size, 200);
    }
}
