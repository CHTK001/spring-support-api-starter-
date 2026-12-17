package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.entity.Product;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper
extends BaseMapper<Product> {
}

