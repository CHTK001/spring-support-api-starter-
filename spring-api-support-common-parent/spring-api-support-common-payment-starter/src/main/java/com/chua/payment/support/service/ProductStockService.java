package com.chua.payment.support.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.StockAdjustCommand;
import com.chua.payment.support.dto.StockQueryDTO;
import com.chua.payment.support.dto.StockSetCommand;
import com.chua.payment.support.entity.ProductStock;
import com.chua.payment.support.vo.ProductStockLogVO;
import com.chua.payment.support.vo.ProductStockVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 商品库存服务：数量按商品一对一维护，调整走原子 SQL，不产生负库存。
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface ProductStockService {

    Page<ProductStockVO> page(StockQueryDTO query);

    /** 出入库记录分页。 */
    Page<ProductStockLogVO> logs(Long productId, Integer page, Integer size);

    List<ProductStockVO> alerts();

    ProductStockVO ensure(Long productId);

    ProductStockVO set(Long productId, StockSetCommand command);

    ProductStockVO adjust(Long productId, StockAdjustCommand command);

    Map<Long, ProductStock> mapByProductIds(Collection<Long> productIds);

    int initMissing();

    void removeForProduct(Long productId);
}
