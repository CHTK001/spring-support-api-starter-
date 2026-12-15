package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.task.timer.Timer;
import com.chua.payment.support.dto.MemberOpenDTO;
import com.chua.payment.support.dto.MemberOpenPayDTO;
import com.chua.payment.support.dto.MemberPlanDTO;
import com.chua.payment.support.entity.MemberOrder;
import com.chua.payment.support.entity.MemberPlan;
import com.chua.payment.support.entity.MemberUser;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.enums.PaymentChannelType;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.MemberOrderMapper;
import com.chua.payment.support.mapper.MemberPlanMapper;
import com.chua.payment.support.mapper.MemberUserMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.service.MemberService;
import com.chua.payment.support.service.PaymentGlobalConfigService;
import com.chua.payment.support.vo.MemberDiscountPreviewVO;
import com.chua.payment.support.vo.MemberOrderVO;
import com.chua.payment.support.vo.MemberPlanVO;
import com.chua.payment.support.vo.MemberUserVO;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * 会员服务实现：套餐 CRUD、开通下单与支付收口、用户会员与折扣试算。
 *
 * <p>重复购买口径：唯一读全局配置 {@code memberRepeatPurchase}（默认 false）——不允许时用户该套餐仍有效直接拒绝下单；
 * 允许时未过期从当前到期时刻叠加时长。到期由进程内时间轮（{@code Timer}）按到期时刻回调置 EXPIRED，
 * 启动时另有扫描兜底把重启期间已到期的行补置过期（{@code MemberExpiryScheduler}）。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Slf4j
@Service("memberService")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "plugin.payment.member", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MemberServiceImpl implements MemberService {

    /**
     * 套餐启用状态
     */
    private static final String PLAN_ENABLED = "ENABLED";
    /**
     * 套餐停用状态
     */
    private static final String PLAN_DISABLED = "DISABLED";
    /**
     * 适用范围：全部商品
     */
    private static final String SCOPE_ALL = "ALL";
    /**
     * 适用范围：指定商户
     */
    private static final String SCOPE_MERCHANT = "MERCHANT";
    /**
     * 适用范围：指定商品
     */
    private static final String SCOPE_PRODUCT = "PRODUCT";
    /**
     * 计费周期：月付
     */
    private static final String CYCLE_MONTH = "MONTH";
    /**
     * 计费周期：年付
     */
    private static final String CYCLE_YEAR = "YEAR";
    /**
     * 用户会员：有效
     */
    private static final String MEMBER_ACTIVE = "ACTIVE";
    /**
     * 用户会员：已过期
     */
    private static final String MEMBER_EXPIRED = "EXPIRED";
    /**
     * 开通订单：待支付
     */
    private static final String ORDER_PENDING = "PENDING";
    /**
     * 开通订单：已开通
     */
    private static final String ORDER_PAID = "PAID";
    /**
     * 开通订单：已取消
     */
    private static final String ORDER_CANCELLED = "CANCELLED";

    /**
     * 会员套餐映射器
     */
    private final MemberPlanMapper memberPlanMapper;
    /**
     * 用户会员映射器
     */
    private final MemberUserMapper memberUserMapper;
    /**
     * 开通订单映射器
     */
    private final MemberOrderMapper memberOrderMapper;
    /**
     * 商户存在性校验，同属支付模块
     */
    private final MerchantMapper merchantMapper;
    /**
     * 全局配置（重复购买开关唯一来源）
     */
    private final PaymentGlobalConfigService globalConfigService;

    /**
     * 会员到期时间轮（进程内单实例；多实例以库内状态为准，到期回调幂等置位）
     */
    private final Timer expiryTimer = Timer.newTimer(512, 1, TimeUnit.MINUTES);

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberPlanVO createPlan(MemberPlanDTO dto) {
        validatePlan(dto);
        if (dto.merchantId() != null) {
            requireMerchant(dto.merchantId());
        }
        MemberPlan plan = new MemberPlan();
        applyPlan(dto, plan);
        plan.setStatus(StringUtils.hasText(dto.status()) ? dto.status() : PLAN_ENABLED);
        plan.setDeleted(0);
        memberPlanMapper.insert(plan);
        return toPlanVO(plan);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberPlanVO updatePlan(Long id, MemberPlanDTO dto) {
        validatePlan(dto);
        MemberPlan plan = requireLockedPlan(id);
        if (hasOpenOrders(plan.getId())) {
            validateIssuedPlanRules(plan, dto);
        } else if (dto.merchantId() != null) {
            requireMerchant(dto.merchantId());
        }
        applyPlan(dto, plan);
        plan.setStatus(StringUtils.hasText(dto.status()) ? dto.status() : plan.getStatus());
        memberPlanMapper.updateById(plan);
        return toPlanVO(plan);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePlan(Long id) {
        MemberPlan plan = requireLockedPlan(id);
        if (hasOpenOrders(plan.getId())) {
            throw new PaymentException("套餐已被开通订单引用，不能删除，可停用");
        }
        return memberPlanMapper.deleteById(plan.getId()) > 0;
    }

    @Override
    public MemberPlanVO getPlan(Long id) {
        return toPlanVO(requirePlan(id));
    }

    @Override
    public Page<MemberPlanVO> pagePlans(int pageNum, int pageSize, Long merchantId, String name, String status) {
        int pn = pageNum < 1 ? 1 : pageNum;
        int ps = pageSize < 1 ? 10 : pageSize;
        LambdaQueryWrapper<MemberPlan> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(MemberPlan::getDeleted).or().eq(MemberPlan::getDeleted, 0));
        if (merchantId != null) {
            wrapper.and(w -> w.isNull(MemberPlan::getMerchantId).or().eq(MemberPlan::getMerchantId, merchantId));
        }
        if (StringUtils.hasText(name)) {
            wrapper.like(MemberPlan::getName, name);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(MemberPlan::getStatus, status);
        }
        wrapper.orderByAsc(MemberPlan::getSortNo).orderByDesc(MemberPlan::getLevel);
        Page<MemberPlan> planPage = memberPlanMapper.selectPage(new Page<>(pn, ps), wrapper);
        Page<MemberPlanVO> voPage = new Page<>(pn, ps, planPage.getTotal());
        voPage.setRecords(planPage.getRecords().stream().map(this::toPlanVO).toList());
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberOrderVO createOpenOrder(MemberOpenDTO dto) {
        validateOpen(dto);
        requireMerchant(dto.merchantId());
        MemberPlan plan = requireLockedPlan(dto.planId());
        if (!PLAN_ENABLED.equals(plan.getStatus())) {
            throw new PaymentException("该会员套餐已停用，不可开通");
        }
        if (plan.getMerchantId() != null && !plan.getMerchantId().equals(dto.merchantId())) {
            throw new PaymentException("该会员套餐不适用于所选商户");
        }
        boolean yearly = CYCLE_YEAR.equalsIgnoreCase(dto.billingCycle());
        BigDecimal amount = yearly ? plan.getYearPrice() : plan.getMonthPrice();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException(yearly ? "该套餐未提供年付价" : "该套餐未配置月付价");
        }
        MemberUser existing = memberUserMapper.selectForUpdate(dto.merchantId(), dto.userId(), plan.getId());
        LocalDateTime now = LocalDateTime.now();
        if (existing != null && MEMBER_ACTIVE.equals(existing.getStatus())
                && existing.getExpireAt() != null && existing.getExpireAt().isAfter(now)
                && !allowRepeatPurchase()) {
            throw new PaymentException("全局配置不允许重复购买：当前会员未过期，不可再次购买");
        }
        MemberOrder order = new MemberOrder();
        order.setOrderNo("MO" + System.currentTimeMillis() + String.format("%04d", (int) (Math.random() * 10000)));
        order.setPlanId(plan.getId());
        order.setPlanName(plan.getName());
        order.setMerchantId(dto.merchantId());
        order.setUserId(dto.userId());
        order.setBillingCycle(yearly ? CYCLE_YEAR : CYCLE_MONTH);
        order.setAmount(amount);
        order.setCurrency("CNY");
        order.setStatus(ORDER_PENDING);
        order.setPayChannelType(StringUtils.hasText(dto.payChannelType()) ? dto.payChannelType() : null);
        order.setRemark(dto.remark());
        order.setDeleted(0);
        memberOrderMapper.insert(order);
        order.setOrderNo("MO" + order.getId());
        memberOrderMapper.updateById(order);
        return toOrderVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberOrderVO payOpenOrder(Long orderId, MemberOpenPayDTO dto) {
        MemberOrder order = requireLockedOrder(orderId);
        return settlePaid(order, dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MemberOrderVO payOpenOrderByPayNo(String payOrderNo, MemberOpenPayDTO dto) {
        if (!StringUtils.hasText(payOrderNo)) {
            throw new PaymentException("关联支付订单号不能为空");
        }
        MemberOrder order = memberOrderMapper.selectOne(new LambdaQueryWrapper<MemberOrder>()
                .eq(MemberOrder::getPayOrderNo, payOrderNo)
                .and(w -> w.isNull(MemberOrder::getDeleted).or().eq(MemberOrder::getDeleted, 0))
                .last("limit 1"));
        if (order == null) {
            throw new PaymentException("会员开通订单不存在");
        }
        MemberOrder locked = requireLockedOrder(order.getId());
        return settlePaid(locked, dto);
    }

    /**
     * 支付收口：PENDING 才开通；PAID 直接回读（幂等）；已取消拒绝。
     */
    private MemberOrderVO settlePaid(MemberOrder order, MemberOpenPayDTO dto) {
        if (ORDER_PAID.equals(order.getStatus())) {
            return toOrderVO(order);
        }
        if (ORDER_CANCELLED.equals(order.getStatus())) {
            throw new PaymentException("开通订单已取消，不可支付开通");
        }
        if (!ORDER_PENDING.equals(order.getStatus())) {
            throw new PaymentException("开通订单状态不允许支付开通");
        }
        MemberPlan plan = requireLockedPlan(order.getPlanId());
        LocalDateTime now = LocalDateTime.now();
        MemberUser member = memberUserMapper.selectForUpdate(order.getMerchantId(), order.getUserId(), plan.getId());
        LocalDateTime startAt;
        LocalDateTime expireAt;
        int days = plan.getDurationDays() == null || plan.getDurationDays() < 1 ? 30 : plan.getDurationDays();
        if (member != null && MEMBER_ACTIVE.equals(member.getStatus())
                && member.getExpireAt() != null && member.getExpireAt().isAfter(now)) {
            // 未过期续期：从当前到期时刻叠加本次时长
            startAt = member.getStartAt() != null ? member.getStartAt() : now;
            expireAt = member.getExpireAt().plusDays(days);
        } else {
            startAt = now;
            expireAt = now.plusDays(days);
        }
        if (member == null) {
            member = new MemberUser();
            member.setPlanId(plan.getId());
            member.setMerchantId(order.getMerchantId());
            member.setUserId(order.getUserId());
            member.setStatus(MEMBER_ACTIVE);
            member.setStartAt(startAt);
            member.setExpireAt(expireAt);
            member.setOpenOrderNo(order.getOrderNo());
            memberUserMapper.insert(member);
        } else {
            member.setStatus(MEMBER_ACTIVE);
            member.setStartAt(startAt);
            member.setExpireAt(expireAt);
            member.setOpenOrderNo(order.getOrderNo());
            memberUserMapper.updateById(member);
        }
        scheduleExpiry(member.getId(), expireAt);
        order.setStatus(ORDER_PAID);
        order.setPaidAmount(dto != null && dto.paidAmount() != null ? dto.paidAmount() : order.getAmount());
        if (dto != null) {
            if (StringUtils.hasText(dto.payOrderNo())) {
                order.setPayOrderNo(dto.payOrderNo());
            }
            if (StringUtils.hasText(dto.thirdPartyNo())) {
                order.setThirdPartyNo(dto.thirdPartyNo());
            }
            if (StringUtils.hasText(dto.payChannelType())) {
                order.setPayChannelType(dto.payChannelType());
            }
        }
        order.setEffectStartAt(startAt);
        order.setEffectExpireAt(expireAt);
        memberOrderMapper.updateById(order);
        return toOrderVO(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelOpenOrder(Long orderId) {
        MemberOrder order = requireLockedOrder(orderId);
        if (ORDER_PAID.equals(order.getStatus())) {
            throw new PaymentException("开通订单已开通，不可取消");
        }
        if (ORDER_CANCELLED.equals(order.getStatus())) {
            return true;
        }
        order.setStatus(ORDER_CANCELLED);
        memberOrderMapper.updateById(order);
        return true;
    }

    @Override
    public MemberOrderVO getOpenOrder(Long id) {
        return toOrderVO(requireOrder(id));
    }

    @Override
    public Page<MemberOrderVO> pageOpenOrders(int pageNum, int pageSize, Long merchantId, Long userId, String status) {
        int pn = pageNum < 1 ? 1 : pageNum;
        int ps = pageSize < 1 ? 10 : pageSize;
        LambdaQueryWrapper<MemberOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(MemberOrder::getDeleted).or().eq(MemberOrder::getDeleted, 0));
        if (merchantId != null) {
            wrapper.eq(MemberOrder::getMerchantId, merchantId);
        }
        if (userId != null) {
            wrapper.eq(MemberOrder::getUserId, userId);
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(MemberOrder::getStatus, status);
        }
        wrapper.orderByDesc(MemberOrder::getCreatedAt);
        Page<MemberOrder> orderPage = memberOrderMapper.selectPage(new Page<>(pn, ps), wrapper);
        Page<MemberOrderVO> voPage = new Page<>(pn, ps, orderPage.getTotal());
        voPage.setRecords(orderPage.getRecords().stream().map(this::toOrderVO).toList());
        return voPage;
    }

    @Override
    public MemberUserVO getActiveMember(Long merchantId, Long userId) {
        if (merchantId == null || userId == null) {
            return null;
        }
        List<MemberUser> rows = memberUserMapper.selectList(new LambdaQueryWrapper<MemberUser>()
                .eq(MemberUser::getMerchantId, merchantId)
                .eq(MemberUser::getUserId, userId)
                .eq(MemberUser::getStatus, MEMBER_ACTIVE)
                .orderByDesc(MemberUser::getExpireAt));
        LocalDateTime now = LocalDateTime.now();
        MemberUser best = null;
        for (MemberUser row : rows) {
            if (row.getExpireAt() != null && row.getExpireAt().isAfter(now)
                    && (best == null || row.getExpireAt().isAfter(best.getExpireAt()))) {
                best = row;
            }
        }
        return best == null ? null : toUserVO(best);
    }

    @Override
    public List<MemberUserVO> listUserMembers(Long merchantId, Long userId) {
        if (merchantId == null || userId == null) {
            return List.of();
        }
        return memberUserMapper.selectList(new LambdaQueryWrapper<MemberUser>()
                        .eq(MemberUser::getMerchantId, merchantId)
                        .eq(MemberUser::getUserId, userId)
                        .orderByDesc(MemberUser::getExpireAt))
                .stream().map(this::toUserVO).toList();
    }

    @Override
    public MemberDiscountPreviewVO previewDiscount(Long merchantId, Long userId, Long productId,
                                                    String channelType, BigDecimal originalAmount) {
        BigDecimal original = originalAmount == null ? BigDecimal.ZERO : originalAmount;
        MemberUserVO active = getActiveMember(merchantId, userId);
        if (active == null || original.compareTo(BigDecimal.ZERO) <= 0) {
            return new MemberDiscountPreviewVO(false, null, null, BigDecimal.ONE, original, original, BigDecimal.ZERO);
        }
        MemberPlan plan = memberPlanMapper.selectById(active.planId());
        if (plan == null || !PLAN_ENABLED.equals(plan.getStatus()) || !discountApplies(plan, merchantId, productId, channelType)) {
            return new MemberDiscountPreviewVO(Boolean.TRUE.equals(active.active()), null, null, BigDecimal.ONE, original, original, BigDecimal.ZERO);
        }
        BigDecimal rate = plan.getDiscountRate() == null ? BigDecimal.ONE : plan.getDiscountRate();
        if (rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            rate = BigDecimal.ONE;
        }
        BigDecimal payable = original.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return new MemberDiscountPreviewVO(true, plan.getId(), plan.getName(), rate, original, payable,
                original.subtract(payable).setScale(2, RoundingMode.HALF_UP));
    }

    @Override
    public MemberDiscountPreviewVO previewDiscountLines(Long merchantId, Long userId, List<Long> productIds,
                                                        String channelType, List<BigDecimal> lineAmounts) {
        if (lineAmounts == null || lineAmounts.isEmpty()) {
            return new MemberDiscountPreviewVO(false, null, null, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal amount : lineAmounts) {
            total = total.add(amount == null ? BigDecimal.ZERO : amount);
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        MemberUserVO active = getActiveMember(merchantId, userId);
        if (active == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return new MemberDiscountPreviewVO(false, null, null, BigDecimal.ONE, total, total, BigDecimal.ZERO);
        }
        MemberPlan plan = memberPlanMapper.selectById(active.planId());
        if (plan == null || !PLAN_ENABLED.equals(plan.getStatus())) {
            return new MemberDiscountPreviewVO(Boolean.TRUE.equals(active.active()), null, null, BigDecimal.ONE, total, total, BigDecimal.ZERO);
        }
        BigDecimal rate = plan.getDiscountRate() == null ? BigDecimal.ONE : plan.getDiscountRate();
        if (rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            rate = BigDecimal.ONE;
        }
        BigDecimal payable = BigDecimal.ZERO;
        boolean anyHit = false;
        for (int i = 0; i < lineAmounts.size(); i++) {
            BigDecimal line = lineAmounts.get(i) == null ? BigDecimal.ZERO : lineAmounts.get(i);
            Long productId = productIds != null && i < productIds.size() ? productIds.get(i) : null;
            if (discountApplies(plan, merchantId, productId, channelType)) {
                anyHit = true;
                payable = payable.add(line.multiply(rate).setScale(2, RoundingMode.HALF_UP));
            } else {
                payable = payable.add(line.setScale(2, RoundingMode.HALF_UP));
            }
        }
        payable = payable.setScale(2, RoundingMode.HALF_UP);
        if (!anyHit) {
            return new MemberDiscountPreviewVO(Boolean.TRUE.equals(active.active()), null, null, BigDecimal.ONE, total, total, BigDecimal.ZERO);
        }
        return new MemberDiscountPreviewVO(true, plan.getId(), plan.getName(), rate, total, payable,
                total.subtract(payable).setScale(2, RoundingMode.HALF_UP));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean expireMemberUser(Long memberUserId) {
        if (memberUserId == null) {
            return false;
        }
        MemberUser member = memberUserMapper.selectById(memberUserId);
        if (member == null || !MEMBER_ACTIVE.equals(member.getStatus())) {
            return false;
        }
        int updated = memberUserMapper.update(null, new LambdaUpdateWrapper<MemberUser>()
                .eq(MemberUser::getId, memberUserId)
                .eq(MemberUser::getStatus, MEMBER_ACTIVE)
                .set(MemberUser::getStatus, MEMBER_EXPIRED));
        return updated > 0;
    }

    /**
     * 注册到期回调到时间轮（延迟按到期时刻计算；已过期直接回调）。
     */
    public void scheduleExpiry(Long memberUserId, LocalDateTime expireAt) {
        if (memberUserId == null || expireAt == null || !expiryTimer.isRunning()) {
            return;
        }
        long delayMs = Math.max(0L, Duration.between(LocalDateTime.now(), expireAt).toMillis());
        expiryTimer.schedule(() -> {
            try {
                expireMemberUser(memberUserId);
            } catch (Exception e) {
                log.warn("[Member] 到期回调置过期失败 memberUserId={}", memberUserId, e);
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 关闭时间轮。
     */
    @PreDestroy
    public void shutdownTimer() {
        expiryTimer.shutdown();
    }

    /**
     * 全局配置是否允许重复购买（唯一来源：pay_global_config.member_repeat_purchase，缺失按不允许）。
     */
    private boolean allowRepeatPurchase() {
        try {
            Boolean value = globalConfigService.getConfigEntity().getMemberRepeatPurchase();
            return value != null && value;
        } catch (Exception e) {
            log.warn("[Member] 读取全局重复购买开关失败，按不允许处理", e);
            return false;
        }
    }

    /**
     * 折扣是否适用于本次下单（渠道支持 + 适用范围）。
     */
    private boolean discountApplies(MemberPlan plan, Long merchantId, Long productId, String channelType) {
        if (StringUtils.hasText(plan.getChannelTypes()) && StringUtils.hasText(channelType)) {
            String wanted = normalizeChannelType(channelType);
            boolean channelOk = Arrays.stream(plan.getChannelTypes().split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .anyMatch(s -> normalizeChannelType(s).equalsIgnoreCase(wanted));
            if (!channelOk) {
                return false;
            }
        }
        String scope = plan.getScopeType() == null ? SCOPE_ALL : plan.getScopeType();
        if (SCOPE_ALL.equals(scope)) {
            return true;
        }
        if (SCOPE_MERCHANT.equals(scope)) {
            return containsId(plan.getScopeIds(), merchantId);
        }
        if (SCOPE_PRODUCT.equals(scope)) {
            return productId != null && containsId(plan.getScopeIds(), productId);
        }
        return false;
    }

    /**
     * 渠道类型归一化：后端枚举码（WECHAT/ALIPAY/WALLET…）为主口径，前端历史中文名做别名兼容，
     * 避免套餐里存「钱包支付」而普通下单传 WALLET 时命中失败。未知值原样返回（大小写不敏感比较在调用处）。
     */
    private String normalizeChannelType(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return value;
        }
        for (PaymentChannelType type : PaymentChannelType.values()) {
            if (type.getCode().equalsIgnoreCase(value) || type.getDescription().equals(value)) {
                return type.getCode();
            }
        }
        return switch (value) {
            case "微信支付", "微信", "小程序支付", "微信Web支付", "微信小程序" -> PaymentChannelType.WECHAT.getCode();
            case "支付宝支付", "支付宝", "支付宝Web支付" -> PaymentChannelType.ALIPAY.getCode();
            case "钱包支付", "钱包" -> PaymentChannelType.WALLET.getCode();
            case "易支付" -> PaymentChannelType.EPAY.getCode();
            case "运营网关" -> PaymentChannelType.COMPOSITE.getCode();
            default -> value;
        };
    }

    private boolean containsId(String csv, Long id) {
        if (!StringUtils.hasText(csv) || id == null) {
            return false;
        }
        return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .anyMatch(s -> s.equals(String.valueOf(id)));
    }

    private void validatePlan(MemberPlanDTO dto) {
        if (dto == null) {
            throw new PaymentException("套餐参数不能为空");
        }
        if (!StringUtils.hasText(dto.name())) {
            throw new PaymentException("套餐名称不能为空");
        }
        if (dto.monthPrice() == null || dto.monthPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("月付价必须大于0");
        }
        if (dto.yearPrice() != null && dto.yearPrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new PaymentException("年付价不能为负数");
        }
        if (dto.durationDays() != null && (dto.durationDays() < 1 || dto.durationDays() > 36500)) {
            throw new PaymentException("有效天数必须在1至36500之间");
        }
        if (dto.discountRate() != null && (dto.discountRate().compareTo(BigDecimal.ZERO) <= 0
                || dto.discountRate().compareTo(BigDecimal.ONE) > 0)) {
            throw new PaymentException("折扣率必须在 0 到 1 之间（1=无折扣）");
        }
        String scope = dto.scopeType() == null ? SCOPE_ALL : dto.scopeType();
        if (!SCOPE_ALL.equals(scope) && !SCOPE_MERCHANT.equals(scope) && !SCOPE_PRODUCT.equals(scope)) {
            throw new PaymentException("折扣适用范围不合法，仅支持 ALL / MERCHANT / PRODUCT");
        }
        if (!SCOPE_ALL.equals(scope) && !StringUtils.hasText(dto.scopeIds())) {
            throw new PaymentException("适用范围为指定商户/商品时必须填写范围ID列表");
        }
        if (StringUtils.hasText(dto.status()) && !PLAN_ENABLED.equals(dto.status()) && !PLAN_DISABLED.equals(dto.status())) {
            throw new PaymentException("套餐状态不合法");
        }
    }

    private void applyPlan(MemberPlanDTO dto, MemberPlan plan) {
        plan.setMerchantId(dto.merchantId());
        plan.setName(dto.name().trim());
        plan.setLevel(dto.level() == null ? 1 : dto.level());
        plan.setDescription(dto.description());
        plan.setMonthPrice(dto.monthPrice());
        plan.setYearPrice(dto.yearPrice() == null ? BigDecimal.ZERO : dto.yearPrice());
        plan.setDurationDays(dto.durationDays() == null ? 30 : dto.durationDays());
        plan.setDiscountRate(dto.discountRate() == null ? BigDecimal.ONE : dto.discountRate());
        plan.setScopeType(dto.scopeType() == null ? SCOPE_ALL : dto.scopeType());
        plan.setScopeIds(dto.scopeIds());
        plan.setChannelTypes(dto.channelTypes());
        plan.setBenefits(dto.benefits());
        plan.setSortNo(dto.sortNo() == null ? 0 : dto.sortNo());
        plan.setRecommended(dto.recommended() != null && dto.recommended() ? 1 : 0);
        plan.setRemark(dto.remark());
    }

    /** 已被开通订单引用的套餐只可改名称、描述、权益、排序、备注与启停。 */
    private void validateIssuedPlanRules(MemberPlan plan, MemberPlanDTO dto) {
        if (!Objects.equals(plan.getMerchantId(), dto.merchantId())
                || !Objects.equals(plan.getLevel(), dto.level() == null ? 1 : dto.level())
                || plan.getMonthPrice() == null || plan.getMonthPrice().compareTo(dto.monthPrice()) != 0
                || (plan.getYearPrice() == null ? BigDecimal.ZERO : plan.getYearPrice())
                        .compareTo(dto.yearPrice() == null ? BigDecimal.ZERO : dto.yearPrice()) != 0
                || !Objects.equals(plan.getDurationDays(), dto.durationDays() == null ? 30 : dto.durationDays())
                || (plan.getDiscountRate() == null ? BigDecimal.ONE : plan.getDiscountRate())
                        .compareTo(dto.discountRate() == null ? BigDecimal.ONE : dto.discountRate()) != 0
                || !Objects.equals(plan.getScopeType(), dto.scopeType() == null ? SCOPE_ALL : dto.scopeType())
                || !Objects.equals(plan.getScopeIds(), dto.scopeIds())
                || !Objects.equals(plan.getChannelTypes(), dto.channelTypes())
                || !Objects.equals(plan.getRecommended(), dto.recommended() != null && dto.recommended() ? 1 : 0)) {
            throw new PaymentException("套餐已被开通订单引用，仅可修改名称、描述、权益、排序、备注与启停状态");
        }
    }

    private boolean hasOpenOrders(Long planId) {
        return memberOrderMapper.selectCount(new LambdaQueryWrapper<MemberOrder>()
                .eq(MemberOrder::getPlanId, planId)) > 0;
    }

    private void validateOpen(MemberOpenDTO dto) {
        if (dto == null) {
            throw new PaymentException("开通参数不能为空");
        }
        if (dto.merchantId() == null || dto.merchantId() <= 0) {
            throw new PaymentException("商户ID不能为空");
        }
        if (dto.userId() == null || dto.userId() <= 0) {
            throw new PaymentException("用户ID不能为空");
        }
        if (dto.planId() == null || dto.planId() <= 0) {
            throw new PaymentException("套餐ID不能为空");
        }
        if (StringUtils.hasText(dto.billingCycle()) && !CYCLE_MONTH.equalsIgnoreCase(dto.billingCycle())
                && !CYCLE_YEAR.equalsIgnoreCase(dto.billingCycle())) {
            throw new PaymentException("计费周期不合法，仅支持 MONTH / YEAR");
        }
    }

    private MemberPlan requireLockedPlan(Long id) {
        if (id == null) {
            throw new PaymentException("套餐不存在");
        }
        MemberPlan plan = memberPlanMapper.selectForUpdate(id);
        if (plan == null) {
            throw new PaymentException("会员套餐不存在");
        }
        return plan;
    }

    private MemberPlan requirePlan(Long id) {
        if (id == null) {
            throw new PaymentException("套餐不存在");
        }
        MemberPlan plan = memberPlanMapper.selectById(id);
        if (plan == null || Integer.valueOf(1).equals(plan.getDeleted())) {
            throw new PaymentException("会员套餐不存在");
        }
        return plan;
    }

    private MemberOrder requireOrder(Long id) {
        if (id == null) {
            throw new PaymentException("开通订单不存在");
        }
        MemberOrder order = memberOrderMapper.selectById(id);
        if (order == null || Integer.valueOf(1).equals(order.getDeleted())) {
            throw new PaymentException("会员开通订单不存在");
        }
        return order;
    }

    private MemberOrder requireLockedOrder(Long id) {
        if (id == null) {
            throw new PaymentException("开通订单不存在");
        }
        MemberOrder order = memberOrderMapper.selectForUpdate(id);
        if (order == null) {
            throw new PaymentException("会员开通订单不存在");
        }
        return order;
    }

    private void requireMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new PaymentException("商户不存在");
        }
    }

    private MemberPlanVO toPlanVO(MemberPlan plan) {
        return new MemberPlanVO(
                plan.getId(), plan.getMerchantId(), plan.getName(), plan.getLevel(), plan.getDescription(),
                plan.getMonthPrice(), plan.getYearPrice(), plan.getDurationDays(), plan.getDiscountRate(),
                plan.getScopeType(), plan.getScopeIds(), plan.getChannelTypes(), plan.getBenefits(),
                plan.getSortNo(), plan.getRecommended() != null && plan.getRecommended() == 1,
                plan.getStatus(), plan.getRemark(), plan.getCreatedAt(), plan.getUpdatedAt());
    }

    private MemberUserVO toUserVO(MemberUser member) {
        String planName = null;
        if (member.getPlanId() != null) {
            MemberPlan plan = memberPlanMapper.selectById(member.getPlanId());
            planName = plan == null ? null : plan.getName();
        }
        boolean active = MEMBER_ACTIVE.equals(member.getStatus())
                && member.getExpireAt() != null && member.getExpireAt().isAfter(LocalDateTime.now());
        return new MemberUserVO(
                member.getId(), member.getPlanId(), planName, member.getMerchantId(), member.getUserId(),
                member.getStatus(), member.getStartAt(), member.getExpireAt(), active,
                member.getOpenOrderNo(), member.getCreatedAt(), member.getUpdatedAt());
    }

    private MemberOrderVO toOrderVO(MemberOrder order) {
        return new MemberOrderVO(
                order.getId(), order.getOrderNo(), order.getPlanId(), order.getPlanName(),
                order.getMerchantId(), order.getUserId(), order.getBillingCycle(), order.getAmount(),
                order.getPaidAmount(), order.getCurrency(), order.getStatus(), order.getPayChannelType(),
                order.getPayOrderNo(), order.getThirdPartyNo(), order.getEffectStartAt(), order.getEffectExpireAt(),
                order.getRemark(), order.getCreatedAt(), order.getUpdatedAt());
    }
}
