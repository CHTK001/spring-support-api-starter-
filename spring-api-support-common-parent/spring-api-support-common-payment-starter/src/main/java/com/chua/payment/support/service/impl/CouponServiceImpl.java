package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.utils.IdUtils;
import com.chua.payment.support.dto.CouponDiscountPreview;
import com.chua.payment.support.dto.CouponIssueDTO;
import com.chua.payment.support.dto.CouponQueryDTO;
import com.chua.payment.support.entity.Coupon;
import com.chua.payment.support.entity.CouponTemplate;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.enums.CouponStatus;
import com.chua.payment.support.enums.CouponType;
import com.chua.payment.support.enums.OrderState;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.CouponMapper;
import com.chua.payment.support.mapper.CouponTemplateMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.service.CouponService;
import com.chua.payment.support.vo.CouponVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户优惠券服务实现，负责发放、下单锁定、核销与退券。
 *
 * <p>核销并发控制：锁定与核销均使用条件更新（仅前序状态可流转），
 * 同一张券被并发下单时只有一个请求能锁定成功。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

    /**
     * 模板启用状态
     */
    private static final String TEMPLATE_STATUS_ENABLED = "ENABLED";
    /**
     * 券号前缀
     */
    private static final String COUPON_NO_PREFIX = "CPN";

    /**
     * 用户优惠券映射器
     */
    private final CouponMapper couponMapper;
    /**
     * 优惠券模板映射器
     */
    private final CouponTemplateMapper couponTemplateMapper;
    /** 订单与券均归支付模块，通过订单真实状态约束占用、核销和退券。 */
    private final PaymentOrderMapper paymentOrderMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<CouponVO> issue(CouponIssueDTO dto) {
        if (dto == null || dto.templateId() == null) {
            throw new PaymentException("优惠券模板不能为空");
        }
        if (dto.userIds() == null || dto.userIds().isEmpty()) {
            throw new PaymentException("发放用户不能为空");
        }
        if (dto.userIds().size() > 1000 || dto.userIds().stream().anyMatch(id -> id == null || id <= 0)) {
            throw new PaymentException("每批最多发放1000个用户，用户ID必须为正整数");
        }
        // 锁定读必须早于限领检查，与模板编辑、删除以及其它节点发放串行。
        CouponTemplate template = couponTemplateMapper.selectForUpdate(dto.templateId());
        if (template == null) {
            throw new PaymentException("优惠券模板不存在");
        }
        if (dto.merchantId() == null || !dto.merchantId().equals(template.getMerchantId())) {
            throw new PaymentException("优惠券模板不属于当前商户");
        }
        if (!TEMPLATE_STATUS_ENABLED.equals(template.getStatus())) {
            throw new PaymentException("优惠券模板已停用");
        }
        Set<Long> userIds = new LinkedHashSet<>(dto.userIds());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireAt = resolveExpireAt(template, now);
        if (!expireAt.isAfter(now)) {
            throw new PaymentException("优惠券模板已过期，不能发放");
        }
        checkPerUserLimit(template, userIds);
        int issueCount = userIds.size();
        reserveQuota(template, issueCount);
        List<Coupon> issued = new ArrayList<>(issueCount);
        for (Long userId : userIds) {
            issued.add(insertCoupon(template, userId, expireAt));
        }
        return issued.stream().map(this::convertToVO).toList();
    }

    @Override
    public Page<CouponVO> page(CouponQueryDTO dto) {
        int pageNum = dto == null || dto.pageNum() == null || dto.pageNum() < 1 ? 1 : dto.pageNum();
        int pageSize = dto == null || dto.pageSize() == null || dto.pageSize() < 1 ? 10 : dto.pageSize();
        LambdaQueryWrapper<Coupon> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0));
        if (dto != null) {
            if (dto.merchantId() != null) {
                wrapper.eq(Coupon::getMerchantId, dto.merchantId());
            }
            if (dto.userId() != null) {
                wrapper.eq(Coupon::getUserId, dto.userId());
            }
            if (StringUtils.hasText(dto.status())) {
                filterStatus(wrapper, dto.status());
            }
            if (StringUtils.hasText(dto.couponNo())) {
                wrapper.eq(Coupon::getCouponNo, dto.couponNo());
            }
        }
        wrapper.orderByDesc(Coupon::getCreatedAt);
        Page<Coupon> couponPage = couponMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<CouponVO> voPage = new Page<>(pageNum, pageSize, couponPage.getTotal());
        voPage.setRecords(couponPage.getRecords().stream().map(this::convertToVO).toList());
        return voPage;
    }

    @Override
    public List<CouponVO> listByUser(Long merchantId, Long userId, String status) {
        if (merchantId == null || userId == null) {
            throw new PaymentException("商户与用户不能为空");
        }
        LambdaQueryWrapper<Coupon> wrapper = new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getMerchantId, merchantId)
                .eq(Coupon::getUserId, userId)
                .and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0));
        if (StringUtils.hasText(status)) {
            filterStatus(wrapper, status);
        }
        wrapper.orderByDesc(Coupon::getCreatedAt);
        return couponMapper.selectList(wrapper).stream().map(this::convertToVO).toList();
    }

    @Override
    public CouponDiscountPreview previewForOrder(Long merchantId, Long userId, String couponNo, BigDecimal orderAmount) {
        if (merchantId == null || userId == null) {
            throw new PaymentException("商户与用户不能为空");
        }
        if (orderAmount == null || orderAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new PaymentException("订单金额不能为负数");
        }
        Coupon coupon = requireByNo(couponNo);
        if (!merchantId.equals(coupon.getMerchantId()) || !userId.equals(coupon.getUserId())) {
            throw new PaymentException("优惠券不属于当前用户");
        }
        if (CouponStatus.FROZEN.name().equals(coupon.getStatus()) || CouponStatus.USED.name().equals(coupon.getStatus())) {
            throw new PaymentException("优惠券已被使用");
        }
        if (CouponStatus.EXPIRED.name().equals(coupon.getStatus())) {
            throw new PaymentException("优惠券已过期");
        }
        if (coupon.getExpireAt() == null || !coupon.getExpireAt().isAfter(LocalDateTime.now())) {
            throw new PaymentException("优惠券已过期");
        }
        if (!CouponStatus.UNUSED.name().equals(coupon.getStatus())) {
            throw new PaymentException("优惠券状态不允许使用");
        }
        CouponTemplate template = requireTemplate(coupon.getTemplateId());
        if (template.getValidStartAt() != null && template.getValidStartAt().isAfter(LocalDateTime.now())) {
            throw new PaymentException("优惠券尚未到使用时间");
        }
        if (coupon.getMinOrderAmount() != null && orderAmount.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new PaymentException("订单金额未达到优惠券使用门槛");
        }
        BigDecimal discount = coupon.getAmount() == null ? BigDecimal.ZERO : coupon.getAmount();
        if (discount.compareTo(orderAmount) > 0) {
            discount = orderAmount;
        }
        return new CouponDiscountPreview(coupon.getId(), discount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reserveForOrder(String couponNo, Long orderId, String orderNo) {
        PaymentOrder order = requireOrder(orderNo);
        if (order == null || !order.getId().equals(orderId) || !StringUtils.hasText(couponNo)
                || !OrderState.PENDING.name().equals(order.getStatus())) {
            throw new PaymentException("优惠券占用订单不合法");
        }
        BigDecimal originalAmount = order.getOrderAmount().add(order.getDiscountAmount() == null ? BigDecimal.ZERO : order.getDiscountAmount());
        CouponDiscountPreview preview = previewForOrder(order.getMerchantId(), order.getUserId(), couponNo, originalAmount);
        if (order.getDiscountAmount() == null || order.getDiscountAmount().compareTo(preview.discountAmount()) != 0
                || findOrderCoupon(order) != null) {
            throw new PaymentException("订单优惠金额或优惠券占用关系不合法");
        }
        Coupon coupon = requireByNo(couponNo);
        int updated = couponMapper.update(null, new LambdaUpdateWrapper<Coupon>()
                .set(Coupon::getStatus, CouponStatus.FROZEN.name())
                .set(Coupon::getOrderId, orderId)
                .set(Coupon::getOrderNo, orderNo)
                .eq(Coupon::getId, coupon.getId())
                .eq(Coupon::getStatus, CouponStatus.UNUSED.name())
                .and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0))
                .gt(Coupon::getExpireAt, LocalDateTime.now()));
        if (updated == 0) {
            throw new PaymentException("优惠券已被使用，下单失败");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assertOrderCoupon(String orderNo, String couponNo) {
        PaymentOrder order = requireOrder(orderNo);
        if (order == null) {
            throw new PaymentException("优惠券关联订单不存在");
        }
        Coupon coupon = findOrderCoupon(order);
        String requested = StringUtils.hasText(couponNo) ? couponNo : null;
        String bound = coupon == null ? null : coupon.getCouponNo();
        if (!java.util.Objects.equals(bound, requested)) {
            throw new PaymentException("业务订单号已存在且优惠券不一致，已释放优惠券的订单请使用新业务订单号");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean confirmUsed(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return false;
        }
        PaymentOrder order = requireOrder(orderNo);
        if (order == null) {
            return false;
        }
        Coupon coupon = findOrderCoupon(order);
        if (coupon == null) {
            return false;
        }
        if (!OrderState.PAID.name().equals(order.getStatus()) && !OrderState.COMPLETED.name().equals(order.getStatus())) {
            throw new PaymentException("仅已支付订单可核销优惠券");
        }
        int updated = couponMapper.update(null, new LambdaUpdateWrapper<Coupon>()
                .set(Coupon::getStatus, CouponStatus.USED.name())
                .set(Coupon::getUsedAt, LocalDateTime.now())
                .eq(Coupon::getOrderNo, orderNo)
                .eq(Coupon::getId, coupon.getId())
                .eq(Coupon::getStatus, CouponStatus.FROZEN.name()));
        if (updated == 0) {
            if (!CouponStatus.USED.name().equals(coupon.getStatus()) || !orderNo.equals(coupon.getOrderNo())) {
                throw new PaymentException("订单优惠券核销失败，原占用状态已变化");
            }
        }
        return updated > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreByOrder(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return false;
        }
        PaymentOrder order = requireOrder(orderNo);
        if (order == null) {
            return false;
        }
        boolean unpaidClosed = OrderState.CANCELLED.name().equals(order.getStatus())
                || OrderState.TIMEOUT.name().equals(order.getStatus()) || OrderState.FAILED.name().equals(order.getStatus());
        boolean fullyRefunded = OrderState.REFUNDED.name().equals(order.getStatus())
                && order.getPaidAmount() != null && order.getPaidAmount().signum() > 0
                && order.getRefundAmount() != null && order.getRefundAmount().compareTo(order.getPaidAmount()) >= 0;
        if (!unpaidClosed && !fullyRefunded) {
            return false;
        }
        // 使用数据库表达式一次更新，避免到期判断与释放之间竞态产生“可用过期券”。
        return couponMapper.update(null, new LambdaUpdateWrapper<Coupon>()
                .setSql("pay_coupon_status = CASE WHEN pay_coupon_expire_at IS NULL OR pay_coupon_expire_at <= {0}"
                        + " THEN 'EXPIRED' ELSE 'UNUSED' END", LocalDateTime.now())
                .set(Coupon::getOrderId, null)
                .set(Coupon::getOrderNo, null)
                .set(Coupon::getUsedAt, null)
                .eq(Coupon::getOrderNo, orderNo)
                .eq(Coupon::getOrderId, order.getId())
                .eq(Coupon::getMerchantId, order.getMerchantId())
                .eq(Coupon::getUserId, order.getUserId())
                .and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0))
                .eq(Coupon::getStatus, unpaidClosed ? CouponStatus.FROZEN.name() : CouponStatus.USED.name())) > 0;
    }

    /**
     * 校验每个用户的领取上限
     *
     * @param template 模板
     * @param userIds  发放用户集合
     */
    private void checkPerUserLimit(CouponTemplate template, Set<Long> userIds) {
        int perUserLimit = template.getPerUserLimit() == null || template.getPerUserLimit() < 1 ? 1 : template.getPerUserLimit();
        for (Long userId : userIds) {
            // 当前读，避免外层事务的 REPEATABLE READ 快照漏掉上一个发放事务。
            long count = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                    .eq(Coupon::getMerchantId, template.getMerchantId())
                    .eq(Coupon::getTemplateId, template.getId())
                    .eq(Coupon::getUserId, userId)
                    .last("FOR UPDATE")).size();
            if (count >= perUserLimit) {
                throw new PaymentException("用户已达到该券领取上限: " + userId);
            }
        }
    }

    /**
     * 原子预留发放名额，防止超发
     *
     * @param template 已持有行锁的模板
     * @param issueCount 本次发放数量
     */
    private void reserveQuota(CouponTemplate template, int issueCount) {
        long historicalCount = couponMapper.countIssuedForUpdate(template.getId());
        long issuedCount = Math.max(template.getIssuedCount() == null ? 0 : template.getIssuedCount(), historicalCount);
        if (issuedCount + issueCount > Integer.MAX_VALUE) {
            throw new PaymentException("优惠券累计发放数量超过上限");
        }
        int updated = couponTemplateMapper.update(null, new LambdaUpdateWrapper<CouponTemplate>()
                .set(CouponTemplate::getIssuedCount, issuedCount + issueCount)
                .eq(CouponTemplate::getId, template.getId())
                .apply("(pay_coupon_template_total_count IS NULL OR pay_coupon_template_total_count = 0"
                        + " OR {0} <= pay_coupon_template_total_count)", issuedCount + issueCount));
        if (updated == 0) {
            throw new PaymentException("优惠券剩余发放数量不足");
        }
    }

    /**
     * 解析券的过期时间：领取后有效天数优先，其次固定有效期
     *
     * @param template 模板
     * @param now      当前时间
     * @return 过期时间
     */
    private LocalDateTime resolveExpireAt(CouponTemplate template, LocalDateTime now) {
        if (template.getValidDays() != null && template.getValidDays() > 0) {
            return now.plusDays(template.getValidDays());
        }
        if (template.getValidEndAt() != null) {
            return template.getValidEndAt();
        }
        throw new PaymentException("优惠券模板缺少有效期配置");
    }

    /**
     * 插入一张用户券
     *
     * @param template 模板
     * @param userId   用户ID
     * @param expireAt 过期时间
     * @return 已插入的券实体
     */
    private Coupon insertCoupon(CouponTemplate template, Long userId, LocalDateTime expireAt) {
        Coupon coupon = new Coupon();
        coupon.setMerchantId(template.getMerchantId());
        coupon.setUserId(userId);
        coupon.setTemplateId(template.getId());
        coupon.setCouponNo(IdUtils.createOrderNo(COUPON_NO_PREFIX));
        coupon.setName(template.getName());
        coupon.setType(template.getType());
        coupon.setAmount(template.getAmount());
        coupon.setMinOrderAmount(template.getMinOrderAmount());
        coupon.setStatus(CouponStatus.UNUSED.name());
        coupon.setExpireAt(expireAt);
        coupon.setDeleted(0);
        couponMapper.insert(coupon);
        return coupon;
    }

    /** 列表状态与实际有效期一致，读取不写库、不缓存券库存。 */
    private void filterStatus(LambdaQueryWrapper<Coupon> wrapper, String status) {
        CouponStatus parsed = CouponStatus.parse(status);
        if (parsed == null) {
            throw new PaymentException("优惠券状态不合法");
        }
        LocalDateTime now = LocalDateTime.now();
        if (parsed == CouponStatus.UNUSED) {
            wrapper.eq(Coupon::getStatus, status).gt(Coupon::getExpireAt, now);
        } else if (parsed == CouponStatus.EXPIRED) {
            wrapper.and(w -> w.eq(Coupon::getStatus, CouponStatus.EXPIRED.name())
                    .or(n -> n.eq(Coupon::getStatus, CouponStatus.UNUSED.name())
                            .and(e -> e.isNull(Coupon::getExpireAt).or().le(Coupon::getExpireAt, now))));
        } else {
            wrapper.eq(Coupon::getStatus, status);
        }
    }

    /** 所有券状态操作只认支付模块的真实订单，不能凭订单号释放已支付券。 */
    private PaymentOrder requireOrder(String orderNo) {
        return paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getOrderNo, orderNo)
                .and(w -> w.isNull(PaymentOrder::getDeleted).or().eq(PaymentOrder::getDeleted, 0))
                .last("FOR UPDATE"));
    }

    /** 券表保存唯一的订单关联，当前读与订单锁保持相同加锁顺序。 */
    private Coupon findOrderCoupon(PaymentOrder order) {
        return couponMapper.selectOne(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getOrderId, order.getId())
                .eq(Coupon::getOrderNo, order.getOrderNo())
                .eq(Coupon::getMerchantId, order.getMerchantId())
                .eq(Coupon::getUserId, order.getUserId())
                .and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0))
                .last("FOR UPDATE"));
    }

    /**
     * 按券号获取券，不存在时抛出异常
     *
     * @param couponNo 券号
     * @return 券实体
     */
    private Coupon requireByNo(String couponNo) {
        if (!StringUtils.hasText(couponNo)) {
            throw new PaymentException("券号不能为空");
        }
        Coupon coupon = couponMapper.selectOne(new LambdaQueryWrapper<Coupon>().eq(Coupon::getCouponNo, couponNo)
                .and(w -> w.isNull(Coupon::getDeleted).or().eq(Coupon::getDeleted, 0)));
        if (coupon == null) {
            throw new PaymentException("优惠券不存在");
        }
        return coupon;
    }

    /**
     * 获取模板，不存在时抛出异常
     *
     * @param id 模板标识
     * @return 模板实体
     */
    private CouponTemplate requireTemplate(Long id) {
        CouponTemplate template = couponTemplateMapper.selectById(id);
        if (template == null || Integer.valueOf(1).equals(template.getDeleted())) {
            throw new PaymentException("优惠券模板不存在");
        }
        return template;
    }

    /**
     * 转换为视图对象
     *
     * @param coupon 券实体
     * @return 券视图对象
     */
    private CouponVO convertToVO(Coupon coupon) {
        CouponType couponType = CouponType.parse(coupon.getType());
        String status = coupon.getStatus();
        if (CouponStatus.UNUSED.name().equals(status)
                && (coupon.getExpireAt() == null || !coupon.getExpireAt().isAfter(LocalDateTime.now()))) {
            status = CouponStatus.EXPIRED.name();
        }
        CouponStatus couponStatus = CouponStatus.parse(status);
        return new CouponVO(
                coupon.getId(),
                coupon.getMerchantId(),
                coupon.getUserId(),
                coupon.getTemplateId(),
                coupon.getCouponNo(),
                coupon.getName(),
                coupon.getType(),
                couponType == null ? coupon.getType() : couponType.getDescription(),
                coupon.getAmount(),
                coupon.getMinOrderAmount(),
                status,
                couponStatus == null ? status : couponStatus.getDescription(),
                coupon.getOrderId(),
                coupon.getOrderNo(),
                coupon.getUsedAt(),
                coupon.getExpireAt(),
                coupon.getCreatedAt());
    }
}
