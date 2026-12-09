package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.StockAdjustCommand;
import com.chua.payment.support.dto.StockQueryDTO;
import com.chua.payment.support.dto.StockSetCommand;
import com.chua.payment.support.entity.Product;
import com.chua.payment.support.entity.ProductStock;
import com.chua.payment.support.entity.ProductStockLog;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.lock.PaymentIdempotentSupport;
import com.chua.payment.support.lock.PaymentLockSupport;
import com.chua.payment.support.mapper.ProductMapper;
import com.chua.payment.support.mapper.ProductStockMapper;
import com.chua.payment.support.mapper.ProductStockLogMapper;
import com.chua.payment.support.service.ProductStockService;
import com.chua.payment.support.vo.ProductStockLogVO;
import com.chua.payment.support.vo.ProductStockVO;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品库存服务实现。
 *
 * @author CH
 * @since 4.0.0.51
 */
@Service
@RequiredArgsConstructor
public class ProductStockServiceImpl implements ProductStockService {

    public static final String STATUS_OUT = "OUT";
    public static final String STATUS_LOW = "LOW";
    public static final String STATUS_NORMAL = "NORMAL";

    private final ProductStockMapper productStockMapper;
    private final ProductStockLogMapper productStockLogMapper;
    private final ProductMapper productMapper;
    private final ObjectProvider<AuthService> authServiceProvider;
    private final PaymentLockSupport lockSupport;
    private final PaymentIdempotentSupport idempotentSupport;

    @Override
    public Page<ProductStockVO> page(StockQueryDTO query) {
        StockQueryDTO condition = query == null ? new StockQueryDTO(null, null, null, null) : query;
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getDeleted, 0).orderByDesc(Product::getId));
        if (StringUtils.hasText(condition.keyword())) {
            String keyword = condition.keyword().trim();
            products = products.stream()
                    .filter(p -> (StringUtils.hasText(p.getName()) && p.getName().contains(keyword))
                            || (StringUtils.hasText(p.getProductNo()) && p.getProductNo().contains(keyword)))
                    .toList();
        }
        if (products.isEmpty()) {
            return new Page<>(condition.pageNum(), condition.pageSize());
        }
        Map<Long, ProductStock> stockMap = mapByProductIds(products.stream().map(Product::getId).toList());
        List<ProductStockVO> all = products.stream()
                .map(p -> toVO(p, stockMap.get(p.getId())))
                .filter(vo -> vo != null && matchesStatus(vo, condition.status()))
                .sorted(Comparator.comparing(ProductStockVO::productId, Comparator.reverseOrder()))
                .toList();
        int from = Math.min((condition.pageNum() - 1) * condition.pageSize(), all.size());
        int to = Math.min(from + condition.pageSize(), all.size());
        Page<ProductStockVO> result = new Page<>(condition.pageNum(), condition.pageSize(), all.size());
        result.setRecords(new ArrayList<>(all.subList(from, to)));
        return result;
    }

    @Override
    public Page<ProductStockLogVO> logs(Long productId, Integer page, Integer size) {
        int pageNum = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 10 : Math.min(size, 200);
        LambdaQueryWrapper<ProductStockLog> wrapper = new LambdaQueryWrapper<ProductStockLog>()
                .orderByDesc(ProductStockLog::getCreatedAt);
        if (productId != null) {
            wrapper.eq(ProductStockLog::getProductId, productId);
        }
        Page<ProductStockLog> source = productStockLogMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<ProductStockLogVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        List<Long> productIds = source.getRecords().stream()
                .map(ProductStockLog::getProductId).filter(java.util.Objects::nonNull).distinct().toList();
        // 空列表调用 selectBatchIds 会生成非法 SQL（IN ( )），必须短路。
        Map<Long, Product> products = productIds.isEmpty()
                ? Collections.emptyMap()
                : productMapper.selectBatchIds(productIds)
                .stream().collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        result.setRecords(source.getRecords().stream().map(log -> {
            Product product = products.get(log.getProductId());
            return new ProductStockLogVO(log.getId(), log.getProductId(),
                    product == null ? null : product.getName(), product == null ? null : product.getProductNo(),
                    log.getChangeType(), log.getDelta(), log.getBeforeQuantity(), log.getAfterQuantity(),
                    log.getReason(), log.getOperator(), log.getCreatedAt());
        }).toList());
        return result;
    }

    @Override
    public List<ProductStockVO> alerts() {
        Map<Long, ProductStock> stockMap = productStockMapper.selectList(new LambdaQueryWrapper<ProductStock>())
                .stream().collect(Collectors.toMap(ProductStock::getProductId, Function.identity(), (a, b) -> a));
        if (stockMap.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, Product> productMap = productMapper.selectBatchIds(stockMap.keySet()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        return productMap.values().stream()
                .map(p -> toVO(p, stockMap.get(p.getId())))
                .filter(vo -> vo != null && !STATUS_NORMAL.equals(vo.status()))
                .sorted(Comparator.comparing(ProductStockVO::productId, Comparator.reverseOrder()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductStockVO ensure(Long productId) {
        if (productId == null) {
            throw new PaymentException("商品标识不能为空");
        }
        return lockSupport.execute(stockLockKey(productId), () -> doEnsure(productId));
    }

    private ProductStockVO doEnsure(Long productId) {
        ProductStock stock = findByProductId(productId);
        if (stock != null) {
            return toVO(productMapper.selectById(productId), stock);
        }
        ProductStock created = new ProductStock();
        created.setProductId(productId);
        created.setQuantity(BigDecimal.ZERO);
        created.setSafetyStock(BigDecimal.ZERO);
        created.setVersion(0);
        LocalDateTime now = LocalDateTime.now();
        created.setCreatedAt(now);
        created.setUpdatedAt(now);
        productStockMapper.insert(created);
        return toVO(productMapper.selectById(productId), created);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductStockVO set(Long productId, StockSetCommand command) {
        if (command == null || command.quantity() == null || command.quantity().signum() < 0) {
            throw new PaymentException("库存数量不能为负数");
        }
        BigDecimal safety = command.safetyStock() == null ? BigDecimal.ZERO : command.safetyStock();
        if (safety.signum() < 0) {
            throw new PaymentException("安全库存不能为负数");
        }
        return lockSupport.execute(stockLockKey(productId), () -> {
            if (StringUtils.hasText(command.requestId())) {
                ProductStockVO applied = idempotentSupport.execute(
                        "set:" + productId + ":" + command.requestId(),
                        () -> doSet(productId, command, safety));
                if (applied != null) {
                    return applied;
                }
                // 重复请求：返回当前库存作为幂等响应，不重复改库
                return toVO(productMapper.selectById(productId), findByProductId(productId));
            }
            return doSet(productId, command, safety);
        });
    }

    private ProductStockVO doSet(Long productId, StockSetCommand command, BigDecimal safety) {
        ProductStock stock = findByProductId(productId);
        if (stock == null) {
            throw new PaymentException("商品库存记录不存在: " + productId);
        }
        // 不走 updateById（实体版本号与 MP 乐观锁参数约定不一致），用 update wrapper 直接落库。
        ProductStock before = stock;
        BigDecimal delta = command.quantity().subtract(before.getQuantity() == null ? BigDecimal.ZERO : before.getQuantity());
        productStockMapper.update(null, new LambdaUpdateWrapper<ProductStock>()
                .eq(ProductStock::getProductId, productId)
                .set(ProductStock::getQuantity, command.quantity())
                .set(ProductStock::getSafetyStock, safety)
                .set(ProductStock::getVersion, (stock.getVersion() == null ? 0 : stock.getVersion()) + 1)
                .set(ProductStock::getUpdatedAt, LocalDateTime.now()));
        writeLog(productId, "SET", delta, before.getQuantity(), command.quantity(), command.reason());
        return toVO(productMapper.selectById(productId), findByProductId(productId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductStockVO adjust(Long productId, StockAdjustCommand command) {
        if (command == null || command.delta() == null || command.delta().signum() == 0) {
            throw new PaymentException("增减数量不能为空或零");
        }
        return lockSupport.execute(stockLockKey(productId), () -> {
            if (StringUtils.hasText(command.requestId())) {
                ProductStockVO applied = idempotentSupport.execute(
                        "adjust:" + productId + ":" + command.requestId(),
                        () -> doAdjust(productId, command));
                if (applied != null) {
                    return applied;
                }
                // 重复请求：返回当前库存作为幂等响应，不重复扣减/入库
                return toVO(productMapper.selectById(productId), findByProductId(productId));
            }
            return doAdjust(productId, command);
        });
    }

    private ProductStockVO doAdjust(Long productId, StockAdjustCommand command) {
        ProductStock before = findByProductId(productId);
        int updated = productStockMapper.adjust(productId, command.delta());
        if (updated == 0) {
            if (findByProductId(productId) == null) {
                throw new PaymentException("商品库存记录不存在: " + productId);
            }
            throw new PaymentException("库存不足，调整后数量不能为负数");
        }
        ProductStock after = findByProductId(productId);
        writeLog(productId, command.delta().signum() > 0 ? "IN" : "OUT", command.delta(),
                before == null ? BigDecimal.ZERO : before.getQuantity(), after.getQuantity(), command.reason());
        return toVO(productMapper.selectById(productId), after);
    }

    @Override
    public Map<Long, ProductStock> mapByProductIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return productStockMapper.selectList(new LambdaQueryWrapper<ProductStock>()
                        .in(ProductStock::getProductId, productIds)).stream()
                .filter(stock -> stock.getProductId() != null)
                .collect(Collectors.toMap(ProductStock::getProductId, Function.identity(), (a, b) -> a));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int initMissing() {
        return lockSupport.execute("payment:stock:init-missing", this::doInitMissing);
    }

    private int doInitMissing() {
        List<Product> products = productMapper.selectList(new LambdaQueryWrapper<Product>()
                .eq(Product::getDeleted, 0));
        if (products.isEmpty()) {
            return 0;
        }
        Map<Long, ProductStock> existing = mapByProductIds(products.stream().map(Product::getId).toList());
        int created = 0;
        LocalDateTime now = LocalDateTime.now();
        for (Product product : products) {
            if (existing.containsKey(product.getId())) {
                continue;
            }
            ProductStock stock = new ProductStock();
            stock.setProductId(product.getId());
            stock.setQuantity(BigDecimal.ZERO);
            stock.setSafetyStock(BigDecimal.ZERO);
            stock.setVersion(0);
            stock.setCreatedAt(now);
            stock.setUpdatedAt(now);
            productStockMapper.insert(stock);
            created++;
        }
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeForProduct(Long productId) {
        if (productId == null) {
            return;
        }
        lockSupport.execute(stockLockKey(productId), () -> productStockMapper.delete(new LambdaQueryWrapper<ProductStock>()
                .eq(ProductStock::getProductId, productId)));
    }

    /**
     * 库存业务锁名称：同一商品的全部库存变更串行执行。
     *
     * @param productId 商品标识
     * @return 锁名称
     */
    private static String stockLockKey(Long productId) {
        return "payment:stock:" + (productId == null ? "unknown" : productId);
    }

    private ProductStock findByProductId(Long productId) {
        if (productId == null) {
            return null;
        }
        List<ProductStock> rows = productStockMapper.selectList(new LambdaQueryWrapper<ProductStock>()
                .eq(ProductStock::getProductId, productId)
                .last("LIMIT 1"));
        return rows.isEmpty() ? null : rows.get(0);
    }

    private ProductStockVO toVO(Product product, ProductStock stock) {
        if (stock == null) {
            return null;
        }
        BigDecimal quantity = stock.getQuantity() == null ? BigDecimal.ZERO : stock.getQuantity();
        BigDecimal safety = stock.getSafetyStock() == null ? BigDecimal.ZERO : stock.getSafetyStock();
        String status;
        if (quantity.signum() <= 0) {
            status = STATUS_OUT;
        } else if (quantity.compareTo(safety) <= 0) {
            status = STATUS_LOW;
        } else {
            status = STATUS_NORMAL;
        }
        return new ProductStockVO(stock.getId(), stock.getProductId(),
                product == null ? null : product.getName(), product == null ? null : product.getProductNo(),
                quantity, safety, status, stock.getUpdatedAt());
    }

    private boolean matchesStatus(ProductStockVO vo, String status) {
        return !StringUtils.hasText(status) || status.equals(vo.status());
    }

    /**
     * 写入一条出入库记录（库存变动流水）。
     *
     * @param productId  商品标识
     * @param changeType IN / OUT / SET
     * @param delta      增减量
     * @param before     变更前数量
     * @param after      变更后数量
     * @param reason     变更原因
     */
    private void writeLog(Long productId, String changeType, BigDecimal delta,
                          BigDecimal before, BigDecimal after, String reason) {
        ProductStockLog log = new ProductStockLog();
        log.setProductId(productId);
        log.setChangeType(changeType);
        log.setDelta(delta);
        log.setBeforeQuantity(before == null ? BigDecimal.ZERO : before);
        log.setAfterQuantity(after == null ? BigDecimal.ZERO : after);
        log.setReason(StringUtils.hasText(reason) ? reason.trim() : null);
        log.setOperator(resolveOperator());
        log.setCreatedAt(LocalDateTime.now());
        productStockLogMapper.insert(log);
    }

    /**
     * 解析当前操作人名称，未接入鉴权或匿名时返回 null。
     *
     * @return 操作人名称
     */
    private String resolveOperator() {
        AuthService authService = authServiceProvider.getIfAvailable();
        CurrentUser user = authService == null ? null : authService.getCurrentUser();
        if (user == null) {
            return null;
        }
        String username = user.getUsername();
        if (StringUtils.hasText(username)) {
            return username;
        }
        String userId = user.getUserId();
        return StringUtils.hasText(userId) && !"0".equals(userId) ? userId : null;
    }
}
