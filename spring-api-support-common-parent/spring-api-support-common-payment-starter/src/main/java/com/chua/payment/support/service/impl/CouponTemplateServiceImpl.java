package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.CouponTemplateDTO;
import com.chua.payment.support.dto.CouponTemplateQueryDTO;
import com.chua.payment.support.entity.CouponTemplate;
import com.chua.payment.support.entity.Coupon;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.enums.CouponType;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.CouponTemplateMapper;
import com.chua.payment.support.mapper.CouponMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.service.CouponTemplateService;
import com.chua.payment.support.vo.CouponTemplateVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 优惠券模板服务实现，负责模板的增删改查。
 *
 * @author CH
 * @since 4.0.0
 */
@Service
@RequiredArgsConstructor
public class CouponTemplateServiceImpl implements CouponTemplateService {

    /**
     * 模板启用状态
     */
    private static final String STATUS_ENABLED = "ENABLED";
    /**
     * 模板停用状态
     */
    private static final String STATUS_DISABLED = "DISABLED";

    /**
     * 优惠券模板映射器
     */
    private final CouponTemplateMapper couponTemplateMapper;
    /** 历史无限量模板可能漏记 issuedCount，删除与编辑须检查实际发券记录。 */
    private final CouponMapper couponMapper;
    /** 商户存在性校验，同属支付模块。 */
    private final MerchantMapper merchantMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponTemplateVO create(CouponTemplateDTO dto) {
        validate(dto);
        requireMerchant(dto.merchantId());
        validateFutureWindow(dto);
        CouponTemplate template = new CouponTemplate();
        applyTemplate(dto, template);
        template.setIssuedCount(0);
        template.setStatus(StringUtils.hasText(dto.status()) ? dto.status() : STATUS_ENABLED);
        template.setDeleted(0);
        couponTemplateMapper.insert(template);
        return convertToVO(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CouponTemplateVO update(Long id, CouponTemplateDTO dto) {
        validate(dto);
        CouponTemplate template = requireLockedTemplate(id);
        if (hasIssued(template)) {
            validateIssuedRules(template, dto);
        } else {
            requireMerchant(dto.merchantId());
            validateFutureWindow(dto);
        }
        applyTemplate(dto, template);
        template.setStatus(StringUtils.hasText(dto.status()) ? dto.status() : template.getStatus());
        couponTemplateMapper.updateById(template);
        return convertToVO(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        CouponTemplate template = requireLockedTemplate(id);
        if (hasIssued(template)) {
            throw new PaymentException("模板已发放优惠券，不能删除，可停用");
        }
        return couponTemplateMapper.deleteById(template.getId()) > 0;
    }

    @Override
    public CouponTemplateVO get(Long id) {
        return convertToVO(requireTemplate(id));
    }

    @Override
    public Page<CouponTemplateVO> page(CouponTemplateQueryDTO dto) {
        int pageNum = dto == null || dto.pageNum() == null || dto.pageNum() < 1 ? 1 : dto.pageNum();
        int pageSize = dto == null || dto.pageSize() == null || dto.pageSize() < 1 ? 10 : dto.pageSize();
        LambdaQueryWrapper<CouponTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(CouponTemplate::getDeleted).or().eq(CouponTemplate::getDeleted, 0));
        if (dto != null) {
            if (dto.merchantId() != null) {
                wrapper.eq(CouponTemplate::getMerchantId, dto.merchantId());
            }
            if (StringUtils.hasText(dto.name())) {
                wrapper.like(CouponTemplate::getName, dto.name());
            }
            if (StringUtils.hasText(dto.status())) {
                wrapper.eq(CouponTemplate::getStatus, dto.status());
            }
        }
        wrapper.orderByDesc(CouponTemplate::getCreatedAt);
        Page<CouponTemplate> templatePage = couponTemplateMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<CouponTemplateVO> voPage = new Page<>(pageNum, pageSize, templatePage.getTotal());
        voPage.setRecords(templatePage.getRecords().stream().map(this::convertToVO).toList());
        return voPage;
    }

    /**
     * 校验模板参数
     *
     * @param dto 模板参数
     */
    private void validate(CouponTemplateDTO dto) {
        if (dto == null) {
            throw new PaymentException("模板参数不能为空");
        }
        if (dto.merchantId() == null || dto.merchantId() <= 0) {
            throw new PaymentException("商户ID不能为空");
        }
        if (!StringUtils.hasText(dto.name())) {
            throw new PaymentException("模板名称不能为空");
        }
        if (CouponType.parse(dto.type()) == null) {
            throw new PaymentException("优惠券类型不合法");
        }
        if (dto.amount() == null || dto.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("优惠金额必须大于0");
        }
        if (dto.minOrderAmount() != null && dto.minOrderAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new PaymentException("最低订单金额不能为负数");
        }
        if (dto.amount().scale() > 2 || (dto.minOrderAmount() != null && dto.minOrderAmount().scale() > 2)) {
            throw new PaymentException("优惠金额与门槛最多保留两位小数");
        }
        if ((dto.totalCount() != null && dto.totalCount() < 0)
                || (dto.perUserLimit() != null && dto.perUserLimit() < 1)) {
            throw new PaymentException("发放总量不能为负数，每人限领必须大于0");
        }
        boolean hasValidDays = dto.validDays() != null;
        boolean hasFixedWindow = dto.validStartAt() != null || dto.validEndAt() != null;
        if (hasValidDays == hasFixedWindow) {
            throw new PaymentException("领取后有效天数与固定有效期必须二选一");
        }
        if (hasValidDays && (dto.validDays() < 1 || dto.validDays() > 36500)) {
            throw new PaymentException("有效天数必须在1至36500之间");
        }
        if (hasFixedWindow && (dto.validStartAt() == null || dto.validEndAt() == null
                || !dto.validStartAt().isBefore(dto.validEndAt()))) {
            throw new PaymentException("固定有效期须填写开始与结束时间，且开始须早于结束");
        }
        if (StringUtils.hasText(dto.status()) && !STATUS_ENABLED.equals(dto.status()) && !STATUS_DISABLED.equals(dto.status())) {
            throw new PaymentException("模板状态不合法");
        }
    }

    /** 显式映射字段；切换有效期模式时允许把旧的可空列写回 null。 */
    private void applyTemplate(CouponTemplateDTO dto, CouponTemplate template) {
        template.setMerchantId(dto.merchantId());
        template.setName(dto.name().trim());
        template.setType(CouponType.parse(dto.type()).name());
        template.setAmount(dto.amount());
        template.setMinOrderAmount(dto.minOrderAmount() == null ? BigDecimal.ZERO : dto.minOrderAmount());
        template.setTotalCount(dto.totalCount() == null ? 0 : dto.totalCount());
        template.setPerUserLimit(dto.perUserLimit() == null ? 1 : dto.perUserLimit());
        template.setValidDays(dto.validDays());
        template.setValidStartAt(dto.validStartAt());
        template.setValidEndAt(dto.validEndAt());
        template.setRemark(dto.remark());
    }

    /** 已发放模板只可变更名称、备注、启停，已领取券的金额和有效期不随管理操作改变。 */
    private void validateIssuedRules(CouponTemplate template, CouponTemplateDTO dto) {
        if (!Objects.equals(template.getMerchantId(), dto.merchantId())
                || !Objects.equals(template.getType(), CouponType.parse(dto.type()).name())
                || template.getAmount().compareTo(dto.amount()) != 0
                || template.getMinOrderAmount().compareTo(dto.minOrderAmount() == null ? BigDecimal.ZERO : dto.minOrderAmount()) != 0
                || !Objects.equals(template.getTotalCount(), dto.totalCount() == null ? 0 : dto.totalCount())
                || !Objects.equals(template.getPerUserLimit(), dto.perUserLimit() == null ? 1 : dto.perUserLimit())
                || !Objects.equals(template.getValidDays(), dto.validDays())
                || !Objects.equals(template.getValidStartAt(), dto.validStartAt())
                || !Objects.equals(template.getValidEndAt(), dto.validEndAt())) {
            throw new PaymentException("模板已发放，仅可修改名称、备注与启停状态");
        }
    }

    /** 兼容旧版无限量发券未累加 issuedCount 的数据，不允许删除发券历史。 */
    private boolean hasIssued(CouponTemplate template) {
        return (template.getIssuedCount() != null && template.getIssuedCount() > 0)
                || couponMapper.countIssuedForUpdate(template.getId()) > 0;
    }

    /** 新增或尚未发放的模板不能设置为已过期。 */
    private void validateFutureWindow(CouponTemplateDTO dto) {
        if (dto.validEndAt() != null && !dto.validEndAt().isAfter(LocalDateTime.now())) {
            throw new PaymentException("固定有效期结束时间必须晚于当前时间");
        }
    }

    /** 商户必须真实存在，不支持前端所称的“平台通用”空商户。 */
    private void requireMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new PaymentException("商户不存在");
        }
    }

    /** 模板写操作与发券共用行锁，避免删改与发放交叉提交。 */
    private CouponTemplate requireLockedTemplate(Long id) {
        CouponTemplate template = couponTemplateMapper.selectForUpdate(id);
        if (template == null) {
            throw new PaymentException("优惠券模板不存在");
        }
        return template;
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
     * @param template 模板实体
     * @return 模板视图对象
     */
    private CouponTemplateVO convertToVO(CouponTemplate template) {
        CouponType couponType = CouponType.parse(template.getType());
        return new CouponTemplateVO(
                template.getId(),
                template.getMerchantId(),
                template.getName(),
                template.getType(),
                couponType == null ? template.getType() : couponType.getDescription(),
                template.getAmount(),
                template.getMinOrderAmount(),
                template.getTotalCount(),
                Math.max(template.getIssuedCount() == null ? 0 : template.getIssuedCount(),
                        Math.toIntExact(couponMapper.selectCount(new LambdaQueryWrapper<Coupon>()
                                .eq(Coupon::getTemplateId, template.getId())))),
                template.getPerUserLimit(),
                template.getValidDays(),
                template.getValidStartAt(),
                template.getValidEndAt(),
                template.getStatus(),
                template.getRemark(),
                template.getCreatedAt(),
                template.getUpdatedAt());
    }
}
