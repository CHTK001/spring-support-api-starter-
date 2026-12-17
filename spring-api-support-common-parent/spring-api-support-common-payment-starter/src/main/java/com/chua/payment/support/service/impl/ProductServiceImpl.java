package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.utils.IdUtils;
import com.chua.payment.support.dto.OrderItemDTO;
import com.chua.payment.support.dto.ProductAuditCommand;
import com.chua.payment.support.dto.ProductDTO;
import com.chua.payment.support.dto.ProductQueryDTO;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.OrderItem;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.entity.Product;
import com.chua.payment.support.entity.ProductDiscountRule;
import com.chua.payment.support.entity.ProductExt;
import com.chua.payment.support.entity.ProductMerchant;
import com.chua.payment.support.entity.ProductStock;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.OrderItemMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.ProductDiscountRuleMapper;
import com.chua.payment.support.mapper.ProductExtMapper;
import com.chua.payment.support.mapper.ProductMapper;
import com.chua.payment.support.mapper.ProductMerchantMapper;
import com.chua.payment.support.service.ProductService;
import com.chua.payment.support.service.ProductStockService;
import com.chua.payment.support.vo.ProductDiscountRuleVO;
import com.chua.payment.support.vo.ProductPurchaseVO;
import com.chua.payment.support.vo.ProductStatsVO;
import com.chua.payment.support.vo.ProductVO;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import com.chua.starter.common.support.user.UserOption;
import com.chua.starter.common.support.user.UserQuery;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Generated;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ProductServiceImpl
implements ProductService {
    private static final BigDecimal NO_DISCOUNT = BigDecimal.ONE;
    private static final String SOURCE_INTERNAL = "INTERNAL";
    private static final String AUDIT_APPROVED = "APPROVED";
    private static final String AUDIT_PENDING = "PENDING";
    private static final String AUDIT_REJECTED = "REJECTED";
    private static final String RULE_ENABLED = "ENABLED";
    private final ProductMapper productMapper;
    private final ProductMerchantMapper productMerchantMapper;
    private final OrderItemMapper orderItemMapper;
    private final PaymentOrderMapper paymentOrderMapper;
    private final MerchantMapper merchantMapper;
    private final ObjectProvider<UserQuery> userQueryProvider;
    private final ObjectProvider<AuthService> authServiceProvider;
    private final ProductExtMapper productExtMapper;
    private final ProductDiscountRuleMapper productDiscountRuleMapper;
    private final ProductStockService productStockService;
    private final ObjectMapper objectMapper;

    @Override
    public Page<ProductVO> page(ProductQueryDTO query) {
        ProductQueryDTO condition = query == null ? new ProductQueryDTO(null, null, null, null, null, null) : query;
        LambdaQueryWrapper wrapper = (LambdaQueryWrapper)((LambdaQueryWrapper)new LambdaQueryWrapper().eq(Product::getDeleted, (Object)0)).orderByDesc(Product::getId);
        if (StringUtils.hasText((String)condition.keyword())) {
            wrapper.and(w -> ((LambdaQueryWrapper)((LambdaQueryWrapper)w.like(Product::getName, (Object)condition.keyword())).or()).like(Product::getProductNo, (Object)condition.keyword()));
        }
        if (StringUtils.hasText((String)condition.status())) {
            wrapper.eq(Product::getStatus, (Object)condition.status());
        }
        if (Boolean.TRUE.equals(condition.discounted())) {
            wrapper.lt(Product::getDiscountRate, (Object)BigDecimal.ONE);
        }
        if (this.applyExtFilters((LambdaQueryWrapper<Product>)wrapper, condition)) {
            return new Page((long)condition.pageNum(), (long)condition.pageSize());
        }
        if (condition.merchantId() != null) {
            List<Long> productIds = this.productMerchantMapper.selectList((Wrapper)new LambdaQueryWrapper().eq(ProductMerchant::getMerchantId, (Object)condition.merchantId())).stream().map(ProductMerchant::getProductId).distinct().toList();
            if (productIds.isEmpty()) {
                return new Page((long)condition.pageNum(), (long)condition.pageSize());
            }
            wrapper.in(Product::getId, productIds);
        }
        Page source = (Page)this.productMapper.selectPage((IPage)new Page((long)condition.pageNum(), (long)condition.pageSize()), (Wrapper)wrapper);
        Page result = new Page(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(this.toVOList(source.getRecords()));
        return result;
    }

    @Override
    public ProductVO get(Long id) {
        Product product = this.requireProduct(id);
        return this.toVOList(List.of(product)).get(0);
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public ProductVO create(ProductDTO dto) {
        return this.doCreate(dto, this.currentUser(), AUDIT_APPROVED, true, false);
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public ProductVO createByUser(ProductDTO dto) {
        CurrentUser user = this.currentUser();
        if (user == null) {
            throw new PaymentException("\u672a\u83b7\u53d6\u5230\u5f53\u524d\u767b\u5f55\u7528\u6237");
        }
        return this.doCreate(dto, user, AUDIT_PENDING, false, true);
    }

    private ProductVO doCreate(ProductDTO dto, CurrentUser operator, String auditStatus, boolean withMerchant, boolean trackOwner) {
        this.validate(dto);
        this.validateRules(dto.discountRules());
        Product product = new Product();
        product.setProductNo((String)(StringUtils.hasText((String)dto.productNo()) ? dto.productNo() : "P" + IdUtils.simpleUuid()));
        product.setName(dto.name());
        product.setDescription(dto.description());
        product.setUnitPrice(dto.unitPrice());
        product.setDiscountRate(this.normalizeDiscountRate(dto.discountRate()));
        product.setStatus(StringUtils.hasText((String)dto.status()) ? dto.status() : RULE_ENABLED);
        product.setDeleted(0);
        product.ensureTimestamps();
        this.productMapper.insert(product);
        if (withMerchant) {
            this.replaceMerchants(product.getId(), dto.merchantIds());
        }
        this.saveExt(product.getId(), dto, operator, auditStatus, trackOwner);
        this.replaceDiscountRules(product.getId(), dto.discountRules());
        this.productStockService.ensure(product.getId());
        return this.get(product.getId());
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public ProductVO update(Long id, ProductDTO dto) {
        this.requireProduct(id);
        this.validate(dto);
        this.validateRules(dto.discountRules());
        Product product = new Product();
        product.setId(id);
        product.setProductNo(dto.productNo());
        product.setName(dto.name());
        product.setDescription(dto.description());
        product.setUnitPrice(dto.unitPrice());
        product.setDiscountRate(this.normalizeDiscountRate(dto.discountRate()));
        product.setStatus(dto.status());
        product.setUpdatedAt(LocalDateTime.now());
        this.productMapper.updateById(product);
        if (dto.merchantIds() != null) {
            this.replaceMerchants(id, dto.merchantIds());
        }
        this.saveExt(id, dto, null, null, false);
        this.replaceDiscountRules(id, dto.discountRules());
        return this.get(id);
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public ProductVO updateByUser(Long id, ProductDTO dto) {
        CurrentUser user = this.requireCurrentUser();
        Product existing = this.requireProduct(id);
        ProductExt ext = (ProductExt)this.productExtMapper.selectById(id);
        if (ext == null || !Objects.equals(ext.getCreatorId(), this.parseUserId(user))) {
            throw new PaymentException("\u53ea\u80fd\u4fee\u6539\u81ea\u5df1\u63d0\u4ea4\u7684\u5546\u54c1");
        }
        ProductDTO sanitized = new ProductDTO(dto.productNo(), dto.name(), dto.description(), dto.unitPrice(), dto.discountRate(), null, null, dto.unit(), dto.images(), dto.ownerId(), dto.ownerName(), dto.discountRules());
        this.update(id, sanitized);
        this.resetAuditToPending(id);
        return this.get(existing.getId());
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public boolean deleteByUser(Long id) {
        CurrentUser user = this.requireCurrentUser();
        this.requireProduct(id);
        ProductExt ext = (ProductExt)this.productExtMapper.selectById(id);
        if (ext == null || !Objects.equals(ext.getCreatorId(), this.parseUserId(user))) {
            throw new PaymentException("\u53ea\u80fd\u5220\u9664\u81ea\u5df1\u63d0\u4ea4\u7684\u5546\u54c1");
        }
        return this.delete(id);
    }

    private void resetAuditToPending(Long productId) {
        LambdaUpdateWrapper wrapper = (LambdaUpdateWrapper)((LambdaUpdateWrapper)((LambdaUpdateWrapper)((LambdaUpdateWrapper)((LambdaUpdateWrapper)((LambdaUpdateWrapper)new LambdaUpdateWrapper().eq(ProductExt::getProductId, (Object)productId)).set(ProductExt::getAuditStatus, (Object)AUDIT_PENDING)).set(ProductExt::getAuditor, null)).set(ProductExt::getAuditRemark, null)).set(ProductExt::getAuditedAt, null)).set(ProductExt::getUpdatedAt, (Object)LocalDateTime.now());
        this.productExtMapper.update(null, (Wrapper)wrapper);
    }

    private CurrentUser requireCurrentUser() {
        CurrentUser user = this.currentUser();
        if (user == null) {
            throw new PaymentException("\u672a\u83b7\u53d6\u5230\u5f53\u524d\u767b\u5f55\u7528\u6237");
        }
        return user;
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public ProductVO audit(Long id, ProductAuditCommand command) {
        boolean exists;
        String status;
        this.requireProduct(id);
        String string = status = command == null ? null : command.status();
        if (!AUDIT_APPROVED.equals(status) && !AUDIT_REJECTED.equals(status)) {
            throw new PaymentException("\u5ba1\u6838\u7ed3\u8bba\u53ea\u80fd\u662f APPROVED \u6216 REJECTED");
        }
        ProductExt ext = (ProductExt)this.productExtMapper.selectById(id);
        boolean bl = exists = ext != null;
        if (!exists) {
            ext = new ProductExt();
            ext.setProductId(id);
            ext.setUnit("\u4ef6");
            ext.setAuditStatus(AUDIT_PENDING);
            ext.setCreatedAt(LocalDateTime.now());
            ext.setUpdatedAt(LocalDateTime.now());
        }
        CurrentUser auditor = this.currentUser();
        ext.setAuditStatus(status);
        ext.setAuditor(this.displayName(auditor));
        ext.setAuditRemark(command.remark());
        ext.setAuditedAt(LocalDateTime.now());
        if (ext.getUnit() == null) {
            ext.setUnit("\u4ef6");
        }
        if (exists) {
            this.productExtMapper.updateById(ext);
        } else {
            this.productExtMapper.insert(ext);
        }
        return this.get(id);
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public boolean updateStatus(Long id, String status) {
        this.requireProduct(id);
        if (!RULE_ENABLED.equals(status) && !"DISABLED".equals(status)) {
            throw new PaymentException("\u5546\u54c1\u72b6\u6001\u53ea\u80fd\u662f ENABLED \u6216 DISABLED");
        }
        Product product = new Product();
        product.setId(id);
        product.setStatus(status);
        return this.productMapper.updateById(product) > 0;
    }

    @Override
    @Transactional(rollbackFor={Exception.class})
    public boolean delete(Long id) {
        this.requireProduct(id);
        Product product = new Product();
        product.setId(id);
        product.setDeleted(1);
        this.productMapper.updateById(product);
        this.productMerchantMapper.delete((Wrapper)new LambdaQueryWrapper().eq(ProductMerchant::getProductId, (Object)id));
        this.productStockService.removeForProduct(id);
        return true;
    }

    @Override
    public ProductService.PricedItems priceItems(Long merchantId, List<OrderItemDTO> items) {
        if (merchantId == null) {
            throw new PaymentException("\u5546\u6237\u4e0d\u80fd\u4e3a\u7a7a");
        }
        if (items == null || items.isEmpty()) {
            throw new PaymentException("\u5546\u54c1\u660e\u7ec6\u4e0d\u80fd\u4e3a\u7a7a");
        }
        LinkedHashMap<Long, Integer> quantities = new LinkedHashMap<Long, Integer>();
        for (OrderItemDTO item : items) {
            int quantity;
            if (item == null || item.productId() == null) {
                throw new PaymentException("\u5546\u54c1\u660e\u7ec6\u7f3a\u5c11\u5546\u54c1\u6807\u8bc6");
            }
            int n = quantity = item.quantity() == null ? 1 : item.quantity();
            if (quantity <= 0) {
                throw new PaymentException("\u5546\u54c1\u6570\u91cf\u5fc5\u987b\u5927\u4e8e\u96f6");
            }
            quantities.merge(item.productId(), quantity, Integer::sum);
        }
        List products = this.productMapper.selectBatchIds(quantities.keySet());
        Map productMap = products.stream().collect(Collectors.toMap(Product::getId, Function.identity(), (a, b) -> a));
        Map<Long, ProductExt> extMap = this.productExtMap(quantities.keySet());
        Map<Long, BigDecimal> activeRates = this.activeDiscountRates(quantities.keySet());
        BigDecimal originalAmount = BigDecimal.ZERO;
        BigDecimal discountAmount = BigDecimal.ZERO;
        ArrayList<OrderItem> result = new ArrayList<OrderItem>();
        for (Map.Entry entry : quantities.entrySet()) {
            Product product = (Product)productMap.get(entry.getKey());
            if (product == null || !Objects.equals(product.getDeleted(), 0) || !RULE_ENABLED.equals(product.getStatus())) {
                throw new PaymentException("\u5546\u54c1\u4e0d\u53ef\u7528: " + String.valueOf(entry.getKey()));
            }
            ProductExt ext = extMap.get(product.getId());
            if (ext != null && StringUtils.hasText((String)ext.getAuditStatus()) && !AUDIT_APPROVED.equals(ext.getAuditStatus())) {
                throw new PaymentException("\u5546\u54c1\u5f85\u5ba1\u6838: " + product.getName());
            }
            Long relationCount = this.productMerchantMapper.selectCount((Wrapper)((LambdaQueryWrapper)new LambdaQueryWrapper().eq(ProductMerchant::getProductId, (Object)product.getId())).eq(ProductMerchant::getMerchantId, (Object)merchantId));
            if (relationCount == null || relationCount == 0L) {
                throw new PaymentException("\u5546\u54c1\u4e0d\u5c5e\u4e8e\u5f53\u524d\u5546\u6237: " + product.getName());
            }
            BigDecimal unitPrice = product.getUnitPrice() == null ? BigDecimal.ZERO : product.getUnitPrice();
            int quantity = (Integer)entry.getValue();
            BigDecimal lineAmount = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal rate = activeRates.getOrDefault(product.getId(), this.normalizeDiscountRate(product.getDiscountRate()));
            BigDecimal lineDiscount = lineAmount.multiply(BigDecimal.ONE.subtract(rate)).setScale(2, RoundingMode.HALF_UP);
            originalAmount = originalAmount.add(lineAmount);
            discountAmount = discountAmount.add(lineDiscount);
            OrderItem item = new OrderItem();
            item.setProductId(product.getId());
            item.setProductNo(product.getProductNo());
            item.setProductName(product.getName());
            item.setUnitPrice(unitPrice);
            item.setQuantity(quantity);
            item.setLineAmount(lineAmount);
            item.setDiscountAmount(lineDiscount);
            item.setSource(SOURCE_INTERNAL);
            result.add(item);
        }
        return new ProductService.PricedItems(originalAmount, discountAmount, result);
    }

    @Override
    public ProductStatsVO stats() {
        long total = this.productMapper.selectCount((Wrapper)new LambdaQueryWrapper().eq(Product::getDeleted, (Object)0));
        long enabled = this.productMapper.selectCount((Wrapper)((LambdaQueryWrapper)new LambdaQueryWrapper().eq(Product::getDeleted, (Object)0)).eq(Product::getStatus, (Object)RULE_ENABLED));
        long pending = this.productExtMapper.selectCount((Wrapper)new LambdaQueryWrapper().eq(ProductExt::getAuditStatus, (Object)AUDIT_PENDING));
        QueryWrapper avgWrapper = (QueryWrapper)((QueryWrapper)((QueryWrapper)new QueryWrapper().select((Object[])new String[]{"AVG(pay_product_discount_rate) AS avg_rate"})).eq((Object)"pay_product_deleted", (Object)0)).lt((Object)"pay_product_discount_rate", (Object)BigDecimal.ONE);
        BigDecimal average = NO_DISCOUNT;
        List avgRows = this.productMapper.selectMaps((Wrapper)avgWrapper);
        if (!avgRows.isEmpty() && ((Map)avgRows.get(0)).get("avg_rate") != null) {
            BigDecimal bd;
            Object raw = ((Map)avgRows.get(0)).get("avg_rate");
            average = raw instanceof BigDecimal ? (bd = (BigDecimal)raw) : new BigDecimal(String.valueOf(raw));
            average = average.setScale(4, RoundingMode.HALF_UP);
        }
        long saleCount = 0L;
        BigDecimal saleAmount = BigDecimal.ZERO;
        QueryWrapper saleWrapper = (QueryWrapper)((QueryWrapper)new QueryWrapper().select((Object[])new String[]{"COALESCE(SUM(pay_order_item_quantity),0) AS qty", "COALESCE(SUM(pay_order_item_line_amount),0) AS amount"})).inSql((Object)"pay_order_item_product_id", "SELECT pay_product_id FROM pay_product WHERE pay_product_deleted = 0");
        List saleRows = this.orderItemMapper.selectMaps((Wrapper)saleWrapper);
        if (!saleRows.isEmpty()) {
            BigDecimal bd;
            saleCount = this.toLong(((Map)saleRows.get(0)).get("qty"));
            Object amount = ((Map)saleRows.get(0)).get("amount");
            saleAmount = amount instanceof BigDecimal ? (bd = (BigDecimal)amount) : BigDecimal.ZERO;
        }
        return new ProductStatsVO(total, enabled, pending, average, saleCount, saleAmount);
    }

    @Override
    public Page<ProductPurchaseVO> purchases(Long productId, Long merchantId, Integer page, Integer size) {
        int pageNum = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 10 : Math.min(size, 200);
        LambdaQueryWrapper wrapper = (LambdaQueryWrapper)new LambdaQueryWrapper().orderByDesc(OrderItem::getCreatedAt);
        if (productId != null) {
            wrapper.eq(OrderItem::getProductId, (Object)productId);
        }
        if (merchantId != null) {
            List<Long> orderIds = this.paymentOrderMapper.selectList((Wrapper)new LambdaQueryWrapper().select(new SFunction[]{PaymentOrder::getId}).eq(PaymentOrder::getMerchantId, (Object)merchantId)).stream().map(PaymentOrder::getId).toList();
            if (orderIds.isEmpty()) {
                return new Page((long)pageNum, (long)pageSize);
            }
            wrapper.in(OrderItem::getOrderId, orderIds);
        }
        Page source = (Page)this.orderItemMapper.selectPage((IPage)new Page((long)pageNum, (long)pageSize), (Wrapper)wrapper);
        Page result = new Page(source.getCurrent(), source.getSize(), source.getTotal());
        List records = source.getRecords();
        Map<Long, String> merchantNames = this.merchantNames(records);
        Map<Long, String> userNames = this.userNames(records);
        Map<Long, PaymentOrder> orders = this.orderMap(records);
        result.setRecords(records.stream().map(item -> {
            PaymentOrder order = (PaymentOrder)orders.get(item.getOrderId());
            return new ProductPurchaseVO(item.getId(), item.getOrderNo(), order == null ? null : (String)merchantNames.get(order.getMerchantId()), order == null ? null : (String)userNames.get(order.getUserId()), item.getProductName(), item.getUnitPrice(), item.getQuantity(), item.getLineAmount(), item.getDiscountAmount(), item.getSource(), item.getCreatedAt());
        }).toList());
        return result;
    }

    private Map<Long, String> merchantNames(List<OrderItem> records) {
        Set ids = records.stream().map(OrderItem::getOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        List orders = this.paymentOrderMapper.selectBatchIds(ids);
        Set merchantIds = orders.stream().map(PaymentOrder::getMerchantId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (merchantIds.isEmpty()) {
            return Map.of();
        }
        HashMap<Long, String> names = new HashMap<Long, String>();
        for (Merchant merchant : this.merchantMapper.selectBatchIds(merchantIds)) {
            if (!StringUtils.hasText((String)merchant.getMerchantName())) continue;
            names.put(merchant.getId(), merchant.getMerchantName());
        }
        return names;
    }

    private Map<Long, String> userNames(List<OrderItem> records) {
        UserQuery userQuery = (UserQuery)this.userQueryProvider.getIfAvailable();
        if (userQuery == null) {
            return Map.of();
        }
        Set ids = records.stream().map(OrderItem::getOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        List<Long> userIds = this.paymentOrderMapper.selectBatchIds(ids).stream().map(PaymentOrder::getUserId).filter(Objects::nonNull).distinct().toList();
        if (userIds.isEmpty()) {
            return Map.of();
        }
        HashMap<Long, String> names = new HashMap<Long, String>();
        for (UserOption user : userQuery.findByUserIds(userIds)) {
            String label;
            if (user == null || user.userId() == null || !StringUtils.hasText((String)(label = StringUtils.hasText((String)user.nickname()) ? user.nickname() : user.username()))) continue;
            names.put(user.userId(), label);
        }
        return names;
    }

    private Map<Long, PaymentOrder> orderMap(List<OrderItem> records) {
        Set ids = records.stream().map(OrderItem::getOrderId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return this.paymentOrderMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(PaymentOrder::getId, Function.identity(), (a, b) -> a));
    }

    private void replaceMerchants(Long productId, List<Long> merchantIds) {
        this.productMerchantMapper.delete((Wrapper)new LambdaQueryWrapper().eq(ProductMerchant::getProductId, (Object)productId));
        if (merchantIds == null || merchantIds.isEmpty()) {
            return;
        }
        for (Long merchantId : merchantIds.stream().distinct().toList()) {
            if (merchantId == null) continue;
            ProductMerchant relation = new ProductMerchant();
            relation.setProductId(productId);
            relation.setMerchantId(merchantId);
            this.productMerchantMapper.insert(relation);
        }
    }

    private List<ProductVO> toVOList(List<Product> products) {
        if (products.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> productIds = products.stream().map(Product::getId).collect(Collectors.toSet());
        List relations = this.productMerchantMapper.selectList((Wrapper)new LambdaQueryWrapper().in(ProductMerchant::getProductId, productIds));
        Map merchantIdsByProduct = relations.stream().collect(Collectors.groupingBy(ProductMerchant::getProductId, Collectors.mapping(ProductMerchant::getMerchantId, Collectors.toList())));
        Set allMerchantIds = merchantIdsByProduct.values().stream().flatMap(Collection::stream).collect(Collectors.toSet());
        Map merchantNames = allMerchantIds.isEmpty() ? Map.of() : this.merchantMapper.selectBatchIds(allMerchantIds).stream().filter(m -> StringUtils.hasText((String)m.getMerchantName())).collect(Collectors.toMap(Merchant::getId, Merchant::getMerchantName, (a, b) -> a));
        Map<Long, ProductExt> extByProduct = this.productExtMap(productIds);
        Map rulesByProduct = productIds.isEmpty() ? Map.of() : this.groupDiscountRules(productIds);
        Map saleByProduct = productIds.isEmpty() ? Map.of() : this.aggregateSales(productIds);
        Map<Long, ProductStock> stockMap = this.productStockService.mapByProductIds(productIds);
        return products.stream().map(product -> {
            BigDecimal stockQuantity;
            List<String> names = merchantIdsByProduct.getOrDefault(product.getId(), List.of()).stream().map(merchantNames::get).filter(StringUtils::hasText).toList();
            ProductExt ext = (ProductExt)extByProduct.get(product.getId());
            long[] sale = saleByProduct.getOrDefault(product.getId(), new long[]{0L, 0L});
            List<ProductDiscountRuleVO> rules = rulesByProduct.getOrDefault(product.getId(), List.of());
            ProductStock stock = (ProductStock)stockMap.get(product.getId());
            BigDecimal bigDecimal = stock == null ? BigDecimal.ZERO : (stockQuantity = stock.getQuantity() == null ? BigDecimal.ZERO : stock.getQuantity());
            String stockStatus = stockQuantity.signum() <= 0 ? "OUT" : (stock != null && stock.getSafetyStock() != null && stockQuantity.compareTo(stock.getSafetyStock()) <= 0 ? "LOW" : "NORMAL");
            return new ProductVO(product.getId(), product.getProductNo(), product.getName(), product.getDescription(), product.getUnitPrice(), product.getDiscountRate(), product.getStatus(), names, product.getCreatedAt(), product.getUpdatedAt(), ext == null || !StringUtils.hasText((String)ext.getUnit()) ? "\u4ef6" : ext.getUnit(), this.parseImages(ext), ext == null ? null : ext.getCreatorName(), ext == null ? null : ext.getOwnerName(), ext == null ? AUDIT_APPROVED : ext.getAuditStatus(), ext == null ? null : ext.getAuditRemark(), ext == null ? null : ext.getAuditedAt(), sale[0], BigDecimal.valueOf(sale[1], 2), rules, this.activeDiscountRate(rules), stockQuantity, stockStatus);
        }).toList();
    }

    private Map<Long, long[]> aggregateSales(Set<Long> productIds) {
        QueryWrapper wrapper = (QueryWrapper)((QueryWrapper)((QueryWrapper)new QueryWrapper().select((Object[])new String[]{"pay_order_item_product_id AS pid", "COALESCE(SUM(pay_order_item_quantity),0) AS qty", "COALESCE(SUM(pay_order_item_line_amount),0) AS amount"})).in((Object)"pay_order_item_product_id", productIds)).groupBy((Object)"pay_order_item_product_id");
        List rows = this.orderItemMapper.selectMaps((Wrapper)wrapper);
        HashMap<Long, long[]> result = new HashMap<Long, long[]>();
        for (Map row : rows) {
            BigDecimal bd;
            Object pid = row.get("pid");
            if (pid == null) continue;
            long qty = this.toLong(row.get("qty"));
            Object v = row.get("amount");
            BigDecimal amount = v instanceof BigDecimal ? (bd = (BigDecimal)v) : BigDecimal.ZERO;
            result.put(Long.valueOf(String.valueOf(pid)), new long[]{qty, amount.movePointRight(2).longValue()});
        }
        return result;
    }

    private long toLong(Object value) {
        long l;
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            Number n = (Number)value;
            l = n.longValue();
        } else {
            l = Long.parseLong(String.valueOf(value));
        }
        return l;
    }

    private Map<Long, List<ProductDiscountRuleVO>> groupDiscountRules(Set<Long> productIds) {
        List rules = this.productDiscountRuleMapper.selectList((Wrapper)((LambdaQueryWrapper)new LambdaQueryWrapper().in(ProductDiscountRule::getProductId, productIds)).orderByAsc(ProductDiscountRule::getStartTime));
        return rules.stream().collect(Collectors.groupingBy(ProductDiscountRule::getProductId, Collectors.mapping(rule -> new ProductDiscountRuleVO(rule.getId(), rule.getProductId(), rule.getName(), rule.getStartTime(), rule.getEndTime(), rule.getDiscountRate(), rule.getStatus()), Collectors.toList())));
    }

    private boolean applyExtFilters(LambdaQueryWrapper<Product> wrapper, ProductQueryDTO condition) {
        boolean includeLegacy;
        boolean hasAudit = StringUtils.hasText((String)condition.auditStatus());
        if (condition.creatorId() == null && !hasAudit) {
            return false;
        }
        LambdaQueryWrapper extWrapper = new LambdaQueryWrapper();
        if (condition.creatorId() != null) {
            extWrapper.eq(ProductExt::getCreatorId, (Object)condition.creatorId());
        }
        if (hasAudit) {
            extWrapper.eq(ProductExt::getAuditStatus, (Object)condition.auditStatus());
        }
        List<Long> matched = this.productExtMapper.selectList((Wrapper)extWrapper).stream().map(ProductExt::getProductId).filter(Objects::nonNull).distinct().toList();
        boolean bl = includeLegacy = AUDIT_APPROVED.equals(condition.auditStatus()) && condition.creatorId() == null;
        if (!includeLegacy) {
            if (matched.isEmpty()) {
                return true;
            }
            wrapper.in(Product::getId, matched);
            return false;
        }
        List<Long> withExt = this.productExtMapper.selectList((Wrapper)new LambdaQueryWrapper().select(new SFunction[]{ProductExt::getProductId})).stream().map(ProductExt::getProductId).filter(Objects::nonNull).distinct().toList();
        if (withExt.isEmpty()) {
            return false;
        }
        if (matched.isEmpty()) {
            wrapper.notIn(Product::getId, withExt);
        } else {
            wrapper.and(w -> ((LambdaQueryWrapper)((LambdaQueryWrapper)w.in(Product::getId, (Collection)matched)).or()).notIn(Product::getId, (Collection)withExt));
        }
        return false;
    }

    private void saveExt(Long productId, ProductDTO dto, CurrentUser operator, String auditStatus, boolean trackOwner) {
        boolean exists;
        ProductExt ext = (ProductExt)this.productExtMapper.selectById(productId);
        boolean bl = exists = ext != null;
        if (!exists) {
            ext = new ProductExt();
            ext.setProductId(productId);
            ext.setUnit("\u4ef6");
            ext.setAuditStatus(StringUtils.hasText((String)auditStatus) ? auditStatus : AUDIT_APPROVED);
            ext.setSaleCount(0);
            ext.setSaleAmount(BigDecimal.ZERO);
            ext.setCreatedAt(LocalDateTime.now());
        }
        if (StringUtils.hasText((String)dto.unit())) {
            ext.setUnit(dto.unit().trim());
        }
        if (dto.images() != null) {
            ext.setImages(this.writeImages(dto.images()));
        }
        if (dto.ownerId() != null || StringUtils.hasText((String)dto.ownerName())) {
            ext.setOwnerId(dto.ownerId());
            ext.setOwnerName(StringUtils.hasText((String)dto.ownerName()) ? dto.ownerName().trim() : this.resolveUserName(dto.ownerId()));
        }
        if (!exists && operator != null) {
            ext.setCreatorName(this.displayName(operator));
            if (trackOwner) {
                ext.setCreatorId(this.parseUserId(operator));
            }
        }
        ext.setUpdatedAt(LocalDateTime.now());
        if (exists) {
            this.productExtMapper.updateById(ext);
        } else {
            this.productExtMapper.insert(ext);
        }
    }

    private void replaceDiscountRules(Long productId, List<ProductDTO.ProductDiscountRuleDTO> rules) {
        if (rules == null) {
            return;
        }
        this.productDiscountRuleMapper.delete((Wrapper)new LambdaQueryWrapper().eq(ProductDiscountRule::getProductId, (Object)productId));
        if (rules.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (ProductDTO.ProductDiscountRuleDTO rule : rules) {
            ProductDiscountRule entity = new ProductDiscountRule();
            entity.setProductId(productId);
            entity.setName(StringUtils.hasText((String)rule.name()) ? rule.name().trim() : null);
            entity.setStartTime(rule.startTime());
            entity.setEndTime(rule.endTime());
            entity.setDiscountRate(this.normalizeDiscountRate(rule.discountRate()));
            entity.setStatus(StringUtils.hasText((String)rule.status()) ? rule.status() : RULE_ENABLED);
            entity.setCreatedAt(now);
            entity.setUpdatedAt(now);
            this.productDiscountRuleMapper.insert(entity);
        }
    }

    private void validateRules(List<ProductDTO.ProductDiscountRuleDTO> rules) {
        if (rules == null || rules.isEmpty()) {
            return;
        }
        ArrayList<ProductDTO.ProductDiscountRuleDTO> enabled = new ArrayList<ProductDTO.ProductDiscountRuleDTO>();
        for (ProductDTO.ProductDiscountRuleDTO rule : rules) {
            String status;
            if (rule == null) {
                throw new PaymentException("\u6298\u6263\u89c4\u5219\u4e0d\u80fd\u4e3a\u7a7a");
            }
            if (rule.startTime() == null || rule.endTime() == null) {
                throw new PaymentException("\u6298\u6263\u65f6\u95f4\u6bb5\u5fc5\u987b\u586b\u5199\u5f00\u59cb\u4e0e\u7ed3\u675f\u65f6\u95f4");
            }
            if (!rule.startTime().isBefore(rule.endTime())) {
                throw new PaymentException("\u6298\u6263\u65f6\u95f4\u6bb5\u7ed3\u675f\u65f6\u95f4\u5fc5\u987b\u665a\u4e8e\u5f00\u59cb\u65f6\u95f4");
            }
            this.normalizeDiscountRate(rule.discountRate());
            String string = status = StringUtils.hasText((String)rule.status()) ? rule.status() : RULE_ENABLED;
            if (!RULE_ENABLED.equals(status) && !"DISABLED".equals(status)) {
                throw new PaymentException("\u6298\u6263\u89c4\u5219\u72b6\u6001\u53ea\u80fd\u662f ENABLED \u6216 DISABLED");
            }
            if (!RULE_ENABLED.equals(status)) continue;
            enabled.add(rule);
        }
        enabled.sort(Comparator.comparing(ProductDTO.ProductDiscountRuleDTO::startTime));
        for (int i = 1; i < enabled.size(); ++i) {
            if (!((ProductDTO.ProductDiscountRuleDTO)enabled.get(i)).startTime().isBefore(((ProductDTO.ProductDiscountRuleDTO)enabled.get(i - 1)).endTime())) continue;
            throw new PaymentException("\u6298\u6263\u65f6\u95f4\u6bb5\u4e0d\u80fd\u91cd\u53e0");
        }
    }

    private Map<Long, BigDecimal> activeDiscountRates(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        LocalDateTime now = LocalDateTime.now();
        List rules = this.productDiscountRuleMapper.selectList((Wrapper)((LambdaQueryWrapper)((LambdaQueryWrapper)((LambdaQueryWrapper)new LambdaQueryWrapper().in(ProductDiscountRule::getProductId, productIds)).eq(ProductDiscountRule::getStatus, (Object)RULE_ENABLED)).le(ProductDiscountRule::getStartTime, (Object)now)).ge(ProductDiscountRule::getEndTime, (Object)now));
        HashMap<Long, BigDecimal> result = new HashMap<Long, BigDecimal>();
        for (ProductDiscountRule rule : rules) {
            BigDecimal rate = this.normalizeDiscountRate(rule.getDiscountRate());
            BigDecimal current = (BigDecimal)result.get(rule.getProductId());
            if (current != null && rate.compareTo(current) >= 0) continue;
            result.put(rule.getProductId(), rate);
        }
        return result;
    }

    private BigDecimal activeDiscountRate(List<ProductDiscountRuleVO> rules) {
        if (rules == null || rules.isEmpty()) {
            return NO_DISCOUNT;
        }
        LocalDateTime now = LocalDateTime.now();
        BigDecimal rate = null;
        for (ProductDiscountRuleVO rule : rules) {
            if (!RULE_ENABLED.equals(rule.status()) || rule.startTime() == null || rule.endTime() == null || rule.startTime().isAfter(now) || rule.endTime().isBefore(now)) continue;
            BigDecimal candidate = this.normalizeDiscountRate(rule.discountRate());
            if (rate != null && candidate.compareTo(rate) >= 0) continue;
            rate = candidate;
        }
        return rate == null ? NO_DISCOUNT : rate;
    }

    private Map<Long, ProductExt> productExtMap(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return this.productExtMapper.selectBatchIds(productIds).stream().filter(ext -> ext.getProductId() != null).collect(Collectors.toMap(ProductExt::getProductId, Function.identity(), (a, b) -> a));
    }

    private String writeImages(List<String> images) {
        List<String> cleaned = images.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList();
        try {
            return this.objectMapper.writeValueAsString(cleaned);
        }
        catch (Exception ex) {
            throw new PaymentException("\u5546\u54c1\u56fe\u7247\u5217\u8868\u683c\u5f0f\u4e0d\u6b63\u786e");
        }
    }

    private CurrentUser currentUser() {
        CurrentUser user;
        AuthService authService = (AuthService)this.authServiceProvider.getIfAvailable();
        CurrentUser currentUser = user = authService == null ? null : authService.getCurrentUser();
        if (user == null || !StringUtils.hasText((String)user.getUserId()) || "0".equals(user.getUserId().trim())) {
            return null;
        }
        return user;
    }

    private Long parseUserId(CurrentUser user) {
        UserQuery userQuery;
        Object sysUserId;
        if (user == null) {
            return null;
        }
        Long parsed = this.parseNumericId(user.getUserId());
        if (parsed != null) {
            return parsed;
        }
        parsed = this.parseNumericId(user.getUid());
        if (parsed != null) {
            return parsed;
        }
        if (user.getExt() != null && (parsed = this.parseNumericId((sysUserId = user.getExt().get("sysUserId")) == null ? null : String.valueOf(sysUserId))) != null) {
            return parsed;
        }
        String login = user.getUsername();
        if (!StringUtils.hasText((String)login)) {
            login = user.getName();
        }
        if (StringUtils.hasText((String)login) && (userQuery = (UserQuery)this.userQueryProvider.getIfAvailable()) != null) {
            String key = login.trim();
            for (UserOption option : userQuery.search(key, 10)) {
                if (option == null || option.userId() == null || !key.equalsIgnoreCase(option.username())) continue;
                return option.userId();
            }
        }
        return null;
    }

    private Long parseNumericId(String value) {
        if (!StringUtils.hasText((String)value)) {
            return null;
        }
        String trimmed = value.trim();
        if ("0".equals(trimmed)) {
            return null;
        }
        try {
            return Long.parseLong(trimmed);
        }
        catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String displayName(CurrentUser user) {
        if (user == null) {
            return null;
        }
        if (StringUtils.hasText((String)user.getName())) {
            return user.getName().trim();
        }
        if (StringUtils.hasText((String)user.getUsername())) {
            return user.getUsername().trim();
        }
        return null;
    }

    private String resolveUserName(Long userId) {
        if (userId == null) {
            return null;
        }
        UserQuery userQuery = (UserQuery)this.userQueryProvider.getIfAvailable();
        if (userQuery == null) {
            return null;
        }
        for (UserOption option : userQuery.findByUserIds(List.of(userId))) {
            if (option == null || !userId.equals(option.userId())) continue;
            return StringUtils.hasText((String)option.nickname()) ? option.nickname() : option.username();
        }
        return null;
    }

    private List<String> parseImages(ProductExt ext) {
        if (ext == null || !StringUtils.hasText((String)ext.getImages())) {
            return List.of();
        }
        try {
            return (List)this.objectMapper.readValue(ext.getImages(), (JavaType)this.objectMapper.getTypeFactory().constructCollectionType(List.class, String.class));
        }
        catch (Exception ex) {
            return List.of();
        }
    }

    private void validate(ProductDTO dto) {
        if (dto == null || !StringUtils.hasText((String)dto.name())) {
            throw new PaymentException("\u5546\u54c1\u540d\u79f0\u4e0d\u80fd\u4e3a\u7a7a");
        }
        if (dto.unitPrice() == null || dto.unitPrice().signum() < 0) {
            throw new PaymentException("\u5546\u54c1\u552e\u4ef7\u4e0d\u80fd\u4e3a\u8d1f\u6570");
        }
    }

    private BigDecimal normalizeDiscountRate(BigDecimal rate) {
        BigDecimal value;
        BigDecimal bigDecimal = value = rate == null ? NO_DISCOUNT : rate;
        if (value.signum() <= 0 || value.compareTo(NO_DISCOUNT) > 0) {
            throw new PaymentException("\u6298\u6263\u7387\u5fc5\u987b\u5728 0 \u5230 1 \u4e4b\u95f4");
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private Product requireProduct(Long id) {
        Product product;
        Product product2 = product = id == null ? null : (Product)this.productMapper.selectById(id);
        if (product == null || !Objects.equals(product.getDeleted(), 0)) {
            throw new PaymentException("\u5546\u54c1\u4e0d\u5b58\u5728: " + id);
        }
        return product;
    }

    @Generated
    public ProductServiceImpl(ProductMapper productMapper, ProductMerchantMapper productMerchantMapper, OrderItemMapper orderItemMapper, PaymentOrderMapper paymentOrderMapper, MerchantMapper merchantMapper, ObjectProvider<UserQuery> userQueryProvider, ObjectProvider<AuthService> authServiceProvider, ProductExtMapper productExtMapper, ProductDiscountRuleMapper productDiscountRuleMapper, ProductStockService productStockService, ObjectMapper objectMapper) {
        this.productMapper = productMapper;
        this.productMerchantMapper = productMerchantMapper;
        this.orderItemMapper = orderItemMapper;
        this.paymentOrderMapper = paymentOrderMapper;
        this.merchantMapper = merchantMapper;
        this.userQueryProvider = userQueryProvider;
        this.authServiceProvider = authServiceProvider;
        this.productExtMapper = productExtMapper;
        this.productDiscountRuleMapper = productDiscountRuleMapper;
        this.productStockService = productStockService;
        this.objectMapper = objectMapper;
    }
}

