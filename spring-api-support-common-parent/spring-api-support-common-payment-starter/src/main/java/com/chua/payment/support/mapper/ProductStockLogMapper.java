package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.entity.ProductStockLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * 出入库记录 Mapper。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Mapper
public interface ProductStockLogMapper extends BaseMapper<ProductStockLog> {
}
