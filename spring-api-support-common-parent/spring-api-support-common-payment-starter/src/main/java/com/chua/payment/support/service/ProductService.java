package com.chua.payment.support.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.OrderItemDTO;
import com.chua.payment.support.dto.ProductAuditCommand;
import com.chua.payment.support.dto.ProductDTO;
import com.chua.payment.support.dto.ProductQueryDTO;
import com.chua.payment.support.entity.OrderItem;
import com.chua.payment.support.vo.ProductPurchaseVO;
import com.chua.payment.support.vo.ProductStatsVO;
import com.chua.payment.support.vo.ProductVO;
import java.math.BigDecimal;
import java.util.List;

public interface ProductService {
    public Page<ProductVO> page(ProductQueryDTO var1);

    public ProductVO get(Long var1);

    public ProductVO create(ProductDTO var1);

    public ProductVO createByUser(ProductDTO var1);

    public ProductVO update(Long var1, ProductDTO var2);

    public ProductVO updateByUser(Long var1, ProductDTO var2);

    public boolean deleteByUser(Long var1);

    public ProductVO audit(Long var1, ProductAuditCommand var2);

    public boolean updateStatus(Long var1, String var2);

    public boolean delete(Long var1);

    public PricedItems priceItems(Long var1, List<OrderItemDTO> var2);

    public ProductStatsVO stats();

    public Page<ProductPurchaseVO> purchases(Long var1, Long var2, Integer var3, Integer var4);

    public record PricedItems(BigDecimal originalAmount, BigDecimal discountAmount, List<OrderItem> items) {
    }
}

