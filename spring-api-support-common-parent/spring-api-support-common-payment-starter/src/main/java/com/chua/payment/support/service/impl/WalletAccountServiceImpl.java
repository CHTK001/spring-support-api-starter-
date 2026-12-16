package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.WalletCancelWithdrawRequest;
import com.chua.payment.support.dto.WalletLogQueryRequest;
import com.chua.payment.support.dto.WalletPayRequest;
import com.chua.payment.support.dto.WalletRefundRequest;
import com.chua.payment.support.dto.WalletRechargeDTO;
import com.chua.payment.support.dto.WalletTransferOpDTO;
import com.chua.payment.support.dto.WalletTransferDTO;
import com.chua.payment.support.dto.WalletWithdrawDTO;
import com.chua.payment.support.dto.WalletWithdrawRequest;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.PaymentGlobalConfig;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.entity.WalletAccount;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.enums.MerchantStatus;
import com.chua.payment.support.enums.OrderState;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.lock.PaymentIdempotentSupport;
import com.chua.payment.support.lock.PaymentLockSupport;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.PaymentGlobalConfigMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.WalletAccountLogMapper;
import com.chua.payment.support.mapper.WalletAccountMapper;
import com.chua.payment.support.service.WalletAccountService;
import com.chua.payment.support.service.WalletLimitService;
import com.chua.payment.support.vo.WalletAccountPageVO;
import com.chua.payment.support.vo.WalletAccountVO;
import com.chua.payment.wallet.WalletAccountSnapshot;
import com.chua.payment.wallet.WalletException;
import com.chua.payment.wallet.WalletLedger;
import com.chua.starter.common.support.strategy.template.IdempotentTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import com.chua.common.support.utils.IdUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
  * 钱包账户服务实现，负责钱包充值、转账、提现、退款等资金操作。
  *
  * @author CH
  * @since 4.0.0.50
  */
@Service
@RequiredArgsConstructor
public class WalletAccountServiceImpl implements WalletAccountService {

     /**
      * 账户状态：已启用
      */
    private static final int STATUS_ENABLED = 1;

     /**
      * 钱包账户映射器
      */
    private final WalletAccountMapper walletAccountMapper;
     /**
      * 钱包账户日志映射器
      */
    private final WalletAccountLogMapper walletAccountLogMapper;
     /**
      * 商户映射器
      */
    private final MerchantMapper merchantMapper;
     /**
      * 钱包限额服务
      */
    private final WalletLimitService walletLimitService;
     /**
      * 幂等模板（提现冻结等独立键仍在使用）
      */
    private final IdempotentTemplate idempotentTemplate;
    /**
     * 幂等门户：复用 utils-common 的 IdempotentFlow，替代旧的 Redis 抢占
     */
    private final PaymentIdempotentSupport paymentIdempotentSupport;
    /**
     * 账户级业务锁：同一账户的资金变动串行，避免余额 CAS 高并发互相打架
     */
    private final PaymentLockSupport paymentLockSupport;
    /**
     * 支付全局配置映射器（券抵扣是否可提现）
     */
    private final PaymentGlobalConfigMapper paymentGlobalConfigMapper;
    /**
     * 支付订单映射器（统计券抵扣后被冻结的金额）
     */
    private final PaymentOrderMapper paymentOrderMapper;
    /**
     * 钱包动账内核（规则在 utils）：本批只切只读路径，写路径仍由本类执行
     */
    private final WalletLedger walletLedger;

    @Override
     /**
      * 获取钱包账户
      * @param merchantId 长整数
      * @param userId 长整数
      * @return 返回值
     */
    public WalletAccountVO getAccount(Long merchantId, Long userId) {
        if (merchantId == null || userId == null) {
            throw new PaymentException("钱包账户不存在");
        }
        // 只读路径已切到 utils 动账内核：异常类型不变，返回字段与既有 VO 一致。
        WalletAccountSnapshot snapshot;
        try {
            snapshot = walletLedger.account(merchantId, userId);
        } catch (WalletException e) {
            throw new PaymentException(e.getMessage());
        }
        return new WalletAccountVO(snapshot.id(), snapshot.merchantId(), snapshot.userId(),
                snapshot.availableBalance(), snapshot.frozenBalance(), snapshot.status(),
                snapshot.createdAt(), snapshot.updatedAt());
    }

    @Override
     /**
      * 钱包充值：校验限额后增加可用余额。
      *
      * @param dto 充值参数，包含商户标识、用户标识、金额、充值单号等
      * @return 充值后的账户视图对象
      */
    public WalletAccountVO recharge(WalletRechargeDTO dto) {
        if (dto == null) {
            throw new PaymentException("充值参数不能为空");
        }
        walletLimitService.validateRechargeLimit(dto.merchantId(), dto.userId(), dto.amount());
        WalletAccount current = findAccount(dto.merchantId(), dto.userId());
        walletLimitService.validateBalanceLimit(
                dto.merchantId(),
                dto.userId(),
                current != null ? scale(current.getAvailableBalance()) : zeroAmount(),
                scale(dto.amount()));
        String bizNo = StringUtils.hasText(dto.rechargeNo()) ? dto.rechargeNo() : generateBizNo("RCH");
        WalletAccount account = applyChange("RECHARGE", bizNo, dto.merchantId(), dto.userId(), dto.amount(), true, true, dto.operator()
            , dto.remark());
        return toVO(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 钱包支付
      * @param request 请求参数
      * @return 支付结果
      */
    public WalletAccountVO pay(WalletPayRequest request) {
        if (request == null) {
            throw new PaymentException("支付参数不能为空");
        }
        WalletAccount account = applyChange("PAY", request.orderNo(), request.merchantId(), request.userId(), request.amount(), false
            , false, request.operator(), request.remark());
        return toVO(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 钱包退款
      * @param request 请求参数
      * @return 退款结果
      */
    public WalletAccountVO refund(WalletRefundRequest request) {
        if (request == null) {
            throw new PaymentException("退款参数不能为空");
        }
        WalletAccount current = findAccount(request.merchantId(), request.userId());
        walletLimitService.validateBalanceLimit(
                request.merchantId(),
                request.userId(),
                current != null ? scale(current.getAvailableBalance()) : zeroAmount(),
                scale(request.amount()));
        WalletAccount account = applyChange("REFUND", request.refundNo(), request.merchantId(), request.userId(), request.amount(), true
            , true, request.operator(), request.remark());
        return toVO(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 转账
      * @param merchantId 商户标识
      * @param fromUserId 转出用户标识
      * @param toUserId 转入用户标识
      * @param amount 金额
      * @param transferNo 转账单号
      * @param operator 操作人
      * @param remark 备注
      * @param dto dto
      */
    public void transfer(WalletTransferOpDTO dto) {
        if (dto.fromUserId() == null || dto.toUserId() == null) {
            throw new PaymentException("转账双方用户不能为空");
        }
        if (dto.fromUserId().equals(dto.toUserId())) {
            throw new PaymentException("转出用户和转入用户不能相同");
        }
         /**
          * 校验参数
          * @param dto.merchantId() 商户标识
          */
        validateArgs(dto.merchantId(), dto.fromUserId(), "TRANSFER_OUT", dto.transferNo(), dto.amount());
         /**
          * 校验商户已启用钱包
          * @param dto.merchantId() 商户标识
          */
        requireWalletEnabledMerchant(dto.merchantId());
        walletLimitService.validateTransferLimit(dto.merchantId(), dto.fromUserId(), dto.amount());
        WalletAccount targetAccount = findAccount(dto.merchantId(), dto.toUserId());
        walletLimitService.validateBalanceLimit(
                dto.merchantId(),
                dto.toUserId(),
                targetAccount != null ? scale(targetAccount.getAvailableBalance()) : zeroAmount(),
                scale(dto.amount()));
         /**
          * 转出扣减可用余额
          * @param dto.transferNo() 转账单号
          */
        applyChange("TRANSFER_OUT", dto.transferNo(), dto.merchantId(), dto.fromUserId(), dto.amount(), false, false, dto.operator(), dto.remark());
         /**
          * 转入增加可用余额
          * @param dto.transferNo() 转账单号
          */
        applyChange("TRANSFER_IN", dto.transferNo(), dto.merchantId(), dto.toUserId(), dto.amount(), true, true, dto.operator(), dto.remark());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 提现
      * @param request 请求参数
      */
    public void withdraw(WalletWithdrawRequest request) {
        if (request == null) {
            throw new PaymentException("提现参数不能为空");
        }
        walletLimitService.validateWithdrawLimit(request.merchantId(), request.userId(), request.amount());
         /**
          * 扣减可用余额
          * @param request.withdrawNo() 提现单号
          */
        applyChange("WITHDRAW", request.withdrawNo(), request.merchantId(), request.userId(), request.amount(), false, false, request
            .operator(), request.remark());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 冻结提现：减少用户可用余额并转入冻结余额，冻结余额不等于实际扣减。
      *
      * @param dto 提现参数，包含商户标识、用户标识、金额、银行卡信息等
      * @return 冻结后的账户视图对象
      */
    public WalletAccountVO freezeForWithdraw(WalletWithdrawDTO dto) {
        if (dto == null) {
            throw new PaymentException("提现参数不能为空");
        }
        if (dto.amount() == null || dto.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("提现金额必须大于零");
        }

        String bizNo = StringUtils.hasText(dto.withdrawNo()) ? dto.withdrawNo() : generateBizNo("WDW");
        String remark = String.format("提现冻结:%s(%s)%s",
                StringUtils.hasText(dto.bankName()) ? dto.bankName() : "银行",
                StringUtils.hasText(dto.bankAccount()) ? dto.bankAccount() : "",
                StringUtils.hasText(dto.remark()) ? ": " + dto.remark() : "");

         /**
          * 校验商户已启用钱包
          * @param dto.merchantId() 商户标识
          */
        requireWalletEnabledMerchant(dto.merchantId());

          /**
           * 校验商户/全局限额：审批链与直扣链共用同一口径（单笔 + 当日累计）
           * @param dto.merchantId() 商户标识
           * @param dto.userId() 用户标识
           * @param dto.amount() 提现金额
           */
        walletLimitService.validateWithdrawLimit(dto.merchantId(), dto.userId(), dto.amount());

        String idempotentKey = "payment:idempotent:wallet:WITHDRAW_FREEZE:" + dto.merchantId() + ":" + dto.userId() + ":" + bizNo;
        if (!idempotentTemplate.tryAcquire(idempotentKey, 10, TimeUnit.MINUTES)) {
            throw new PaymentException("请求正在处理中，请勿重复提交");
        }

        try {
            {
                WalletAccount account = requireAccount(dto.merchantId(), dto.userId(), false);
                 /**
                  * 校验账户已启用
                  * @param account 账户
                  */
                ensureAccountEnabled(account);

                BigDecimal delta = scale(dto.amount());
                // 冻结：可用余额→冻结余额的原子转移，条件保证不透支，不依赖读到的快照。
                int updated = walletAccountMapper.update(null, new LambdaUpdateWrapper<WalletAccount>()
                        .eq(WalletAccount::getId, account.getId())
                        .ge(WalletAccount::getAvailableBalance, delta)
                        .setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance - " + delta.toPlainString())
                        .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance + " + delta.toPlainString()));
                if (updated <= 0) {
                    throw new PaymentException("钱包余额不足");
                }
                WalletAccount latest = walletAccountMapper.selectById(account.getId());
                BigDecimal availAfter = scale(latest.getAvailableBalance());
                BigDecimal availBefore = availAfter.add(delta);

                WalletAccountLog log = new WalletAccountLog();
                log.setMerchantId(dto.merchantId());
                log.setUserId(dto.userId());
                log.setBizType("WITHDRAW");
                log.setBizNo(bizNo);
                log.setChangeType("OUT");
                log.setChangeAmount(delta);
                log.setBalanceBefore(availBefore);
                log.setBalanceAfter(availAfter);
                log.setOperator(StringUtils.hasText(dto.operator()) ? dto.operator() : "system");
                log.setRemark(remark);
                walletAccountLogMapper.insert(log);
                return toVO(latest);
            }
        } finally {
            idempotentTemplate.release(idempotentKey);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 确认提现到账：扣减冻结余额
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @param bizNo 业务单号
      * @param amount 金额
      */
    public void confirmWithdraw(Long merchantId, Long userId, String bizNo, BigDecimal amount) {
        if (merchantId == null || userId == null || !StringUtils.hasText(bizNo) || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("参数不完整");
        }

         // 幂等性检查：已确认的提现不再重复处理
        Long existingLog = walletAccountLogMapper.selectCount(new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getUserId, userId)
                .eq(WalletAccountLog::getBizType, "WITHDRAW_CONFIRM")
                .eq(WalletAccountLog::getBizNo, bizNo));
        if (existingLog != null && existingLog > 0) {
            throw new PaymentException("提现已确认到账，请勿重复操作");
        }

        WalletAccount account = requireAccount(merchantId, userId, false);
        BigDecimal delta = scale(amount);
        // 确认提现：扣减冻结余额的原子更新，条件保证冻结余额足够，不依赖读到的快照。
        int updated = walletAccountMapper.update(null, new LambdaUpdateWrapper<WalletAccount>()
                .eq(WalletAccount::getId, account.getId())
                .ge(WalletAccount::getFrozenBalance, delta)
                .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance - " + delta.toPlainString()));
        if (updated <= 0) {
            throw new PaymentException("冻结余额不足");
        }
        WalletAccount latest = walletAccountMapper.selectById(account.getId());
        BigDecimal frozenAfter = scale(latest.getFrozenBalance());
        BigDecimal frozenBefore = frozenAfter.add(delta);

        WalletAccountLog log = new WalletAccountLog();
        log.setMerchantId(merchantId);
        log.setUserId(userId);
        log.setBizType("WITHDRAW_CONFIRM");
        log.setBizNo(bizNo);
        log.setChangeType("OUT");
        log.setChangeAmount(delta);
        log.setBalanceBefore(frozenBefore);
        log.setBalanceAfter(frozenAfter);
        log.setOperator("system");
        log.setRemark("提现到账确认");
        walletAccountLogMapper.insert(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 取消提现：释放冻结余额回可用余额
      * @param request 请求参数
      */
    public void cancelWithdraw(WalletCancelWithdrawRequest request) {
        if (request == null) {
            throw new PaymentException("取消提现参数不能为空");
        }
        Long merchantId = request.merchantId();
        Long userId = request.userId();
        String bizNo = request.bizNo();
        BigDecimal amount = request.amount();
        String remark = request.remark();

        if (merchantId == null || userId == null || bizNo == null || bizNo.isEmpty() || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("参数不完整");
        }

         // 幂等性检查：已取消的提现不再重复处理
        Long existingLog = walletAccountLogMapper.selectCount(new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getUserId, userId)
                .eq(WalletAccountLog::getBizType, "WITHDRAW_CANCEL")
                .eq(WalletAccountLog::getBizNo, bizNo));
        if (existingLog != null && existingLog > 0) {
            throw new PaymentException("提现已取消，请勿重复操作");
        }

        {
            WalletAccount account = requireAccount(merchantId, userId, false);
            BigDecimal delta = scale(amount);
            // 取消提现：冻结余额→可用余额的原子转移，条件保证冻结余额足够，不依赖读到的快照。
            int updated = walletAccountMapper.update(null, new LambdaUpdateWrapper<WalletAccount>()
                    .eq(WalletAccount::getId, account.getId())
                    .ge(WalletAccount::getFrozenBalance, delta)
                    .setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance + " + delta.toPlainString())
                    .setSql("pay_wallet_account_frozen_balance = pay_wallet_account_frozen_balance - " + delta.toPlainString()));
            if (updated <= 0) {
                throw new PaymentException("冻结余额不足");
            }
            WalletAccount latest = walletAccountMapper.selectById(account.getId());
            BigDecimal availAfter = scale(latest.getAvailableBalance());
            BigDecimal availBefore = availAfter.subtract(delta);

            WalletAccountLog log = new WalletAccountLog();
            log.setMerchantId(merchantId);
            log.setUserId(userId);
            log.setBizType("WITHDRAW_CANCEL");
            log.setBizNo(bizNo);
            log.setChangeType("IN");
            log.setChangeAmount(delta);
            log.setBalanceBefore(availBefore);
            log.setBalanceAfter(availAfter);
            log.setOperator("system");
            log.setRemark(StringUtils.hasText(remark) ? remark : "取消提现解冻");
            walletAccountLogMapper.insert(log);
            return;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 提现失败退还（审批通过扣冻结后打款未成时退回可用余额）
      *
      * <p>幂等：同一业务单号只留痕一次，再次调用直接返回，不重复加回可用余额。</p>
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @param bizNo 业务单号
      * @param amount 金额
      */
    public void refundWithdraw(Long merchantId, Long userId, String bizNo, BigDecimal amount) {
        if (merchantId == null || userId == null || bizNo == null || bizNo.isEmpty() || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("参数不完整");
        }
        BigDecimal delta = scale(amount);
        Long existingLog = walletAccountLogMapper.selectCount(new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getUserId, userId)
                .eq(WalletAccountLog::getBizType, "WITHDRAW_REFUND")
                .eq(WalletAccountLog::getBizNo, bizNo));
        if (existingLog != null && existingLog > 0) {
            return;
        }

        WalletAccount account = requireAccount(merchantId, userId, false);
        BigDecimal deltaValue = delta;
        int updated = walletAccountMapper.update(null, new LambdaUpdateWrapper<WalletAccount>()
                .eq(WalletAccount::getId, account.getId())
                .setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance + " + deltaValue.toPlainString()));
        if (updated <= 0) {
            throw new PaymentException("钱包账户更新失败");
        }
        WalletAccount latest = walletAccountMapper.selectById(account.getId());
        BigDecimal availAfter = scale(latest.getAvailableBalance());
        BigDecimal availBefore = availAfter.subtract(deltaValue);

        WalletAccountLog log = new WalletAccountLog();
        log.setMerchantId(merchantId);
        log.setUserId(userId);
        log.setBizType("WITHDRAW_REFUND");
        log.setBizNo(bizNo);
        log.setChangeType("IN");
        log.setChangeAmount(deltaValue);
        log.setBalanceBefore(availBefore);
        log.setBalanceAfter(availAfter);
        log.setOperator("system");
        log.setRemark("提现到账失败退还");
        walletAccountLogMapper.insert(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 确保钱包账户存在
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      */
    public void ensureAccount(Long merchantId, Long userId) {
         /**
          * 获取或创建账户
          * @param merchantId 商户标识
          * @param userId 用户标识
          * @param true 不存在时创建
          */
        requireAccount(merchantId, userId, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 转账
      *
      * @param dto dto
      * @return 转账结果
      */
    public WalletAccountVO transfer(WalletTransferDTO dto) {
        if (dto == null) {
            throw new PaymentException("转账参数不能为空");
        }
        if (dto.fromUserId().equals(dto.toUserId())) {
            throw new PaymentException("不能转账给自己");
        }
        String bizNo = StringUtils.hasText(dto.transferNo()) ? dto.transferNo() : generateBizNo("TRF");

         /**
          * 转出扣减可用余额
          * @param bizNo 业务单号
          * @param dto.merchantId() 商户标识
          */
        applyChange("TRANSFER_OUT", bizNo, dto.merchantId(), dto.fromUserId(), dto.amount(), false, false, dto.operator(), "转账给用户" + dto
            .toUserId() + (StringUtils.hasText(dto.remark()) ? ": " + dto.remark() : ""));
        WalletAccount toAccount = applyChange("TRANSFER_IN", bizNo, dto.merchantId(), dto.toUserId(), dto.amount(), true, true, dto
            .operator(), "来自用户" + dto.fromUserId() + "的转账" + (StringUtils.hasText(dto.remark()) ? ": " + dto.remark() : ""));

        return toVO(toAccount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 执行提现操作：直接扣减可用余额。
      *
      * @param dto 提现参数，包含商户标识、用户标识、金额、银行卡信息等
      * @return 提现后的账户视图对象
      */
    public WalletAccountVO withdraw(WalletWithdrawDTO dto) {
        if (dto == null) {
            throw new PaymentException("提现参数不能为空");
        }
        if (!StringUtils.hasText(dto.bankAccount())) {
            throw new PaymentException("银行账号不能为空");
        }
        String bizNo = StringUtils.hasText(dto.withdrawNo()) ? dto.withdrawNo() : generateBizNo("WDW");
        String remark = String.format("提现:%s(%s)%s",
                StringUtils.hasText(dto.bankName()) ? dto.bankName() : "银行",
                dto.bankAccount(),
                StringUtils.hasText(dto.remark()) ? ": " + dto.remark() : "");

        WalletAccount account = applyChange("WITHDRAW", bizNo, dto.merchantId(), dto.userId(), dto.amount(), false, false, dto.operator(), remark);
        return toVO(account);
    }

    @Override
     /**
      * 分页查询钱包账户
      * @param merchantId 长整数
      * @param pageNum 整数
      * @param pageSize 整数
      * @return 返回值
     */
    public Page<WalletAccount> pageAccounts(int pageNum, int pageSize, Long merchantId) {
        LambdaQueryWrapper<WalletAccount> wrapper = new LambdaQueryWrapper<WalletAccount>()
                .orderByDesc(WalletAccount::getCreatedAt);
        if (merchantId != null) {
            wrapper.eq(WalletAccount::getMerchantId, merchantId);
        }
        return walletAccountMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    /**
     * 分页查询钱包账户视图（带商户名称、券冻结与可提现余额）。
     *
     * @param pageNum 页码
     * @param pageSize 每页大小
     * @param merchantId 商户标识
     * @return 账户视图分页
     */
    public Page<WalletAccountPageVO> pageAccountViews(int pageNum, int pageSize, Long merchantId) {
        Page<WalletAccount> source = pageAccounts(pageNum, pageSize, merchantId);
        List<WalletAccount> records = source.getRecords();
        Map<Long, String> merchantNames = Collections.emptyMap();
        List<Long> merchantIds = records.stream()
                .map(WalletAccount::getMerchantId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!merchantIds.isEmpty()) {
            merchantNames = merchantMapper.selectBatchIds(merchantIds).stream()
                    .filter(item -> item.getId() != null)
                    .collect(Collectors.toMap(Merchant::getId,
                            item -> StringUtils.hasText(item.getMerchantName()) ? item.getMerchantName() : "",
                            (left, right) -> left));
        }
        Map<String, BigDecimal> couponFrozen = loadCouponFrozenByAccount(records);
        List<WalletAccountPageVO> rows = new ArrayList<>(records.size());
        for (WalletAccount account : records) {
            BigDecimal available = account.getAvailableBalance() == null ? BigDecimal.ZERO : account.getAvailableBalance();
            BigDecimal frozen = account.getFrozenBalance() == null ? BigDecimal.ZERO : account.getFrozenBalance();
            // 券抵扣冻结金额按订单实时推导，不读从未写入的 coupon_frozen_amount 列
            BigDecimal coupon = couponFrozen.getOrDefault(
                    accountKey(account.getMerchantId(), account.getUserId()), BigDecimal.ZERO);
            BigDecimal withdrawable = available.subtract(coupon).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            rows.add(new WalletAccountPageVO(account.getId(), account.getMerchantId(),
                    merchantNames.get(account.getMerchantId()), account.getUserId(), null,
                    available, frozen, coupon, withdrawable, account.getStatus(),
                    null, account.getCreatedAt(), account.getUpdatedAt()));
        }
        Page<WalletAccountPageVO> result = new Page<>(source.getCurrent(), source.getSize(), source.getTotal());
        result.setRecords(rows);
        return result;
    }

    @Override
    /**
     * 计算优惠券抵扣后被冻结、不可提现的金额
     * @param merchantId 长整数
     * @param userId 长整数
     * @return 返回值
     */
    public BigDecimal couponFrozenAmount(Long merchantId, Long userId) {
        if (merchantId == null || userId == null) {
            return BigDecimal.ZERO;
        }
        return couponFrozenByUser(merchantId, List.of(userId)).getOrDefault(userId, BigDecimal.ZERO);
    }

    /**
     * 按账户维度批量加载券抵扣冻结金额。
     *
     * @param accounts 账户列表
     * @return 键为 {@code merchantId:userId} 的冻结金额
     */
    private Map<String, BigDecimal> loadCouponFrozenByAccount(List<WalletAccount> accounts) {
        if (accounts == null || accounts.isEmpty() || couponDeductWithdrawable()) {
            return Collections.emptyMap();
        }
        Map<Long, List<Long>> userIdsByMerchant = accounts.stream()
                .filter(item -> item.getMerchantId() != null && item.getUserId() != null)
                .collect(Collectors.groupingBy(WalletAccount::getMerchantId,
                        Collectors.mapping(WalletAccount::getUserId, Collectors.toList())));
        Map<String, BigDecimal> result = new HashMap<>();
        userIdsByMerchant.forEach((merchantId, userIds) -> couponFrozenByUser(merchantId, userIds.stream().distinct().toList())
                .forEach((userId, amount) -> result.put(accountKey(merchantId, userId), amount)));
        return result;
    }

    /**
     * 账户维度键。
     *
     * @param merchantId 商户标识
     * @param userId     用户标识
     * @return 键
     */
    private String accountKey(Long merchantId, Long userId) {
        return merchantId + ":" + userId;
    }

    /**
     * 券抵扣是否可提现（全局配置缺省或为真时不做抵扣冻结）。
     *
     * @return true 表示可提现，无需冻结
     */
    private boolean couponDeductWithdrawable() {
        PaymentGlobalConfig config = paymentGlobalConfigMapper.selectOne(
                new LambdaQueryWrapper<PaymentGlobalConfig>()
                        .eq(PaymentGlobalConfig::getConfigKey, "DEFAULT")
                        .last("limit 1"));
        return config == null || !Boolean.FALSE.equals(config.getCouponDeductWithdrawable());
    }

    /**
     * 统计指定商户下一批用户「券抵扣且仍生效」的金额。
     *
     * <p>状态口径与 {@code CouponServiceImpl#restoreByOrder} 一致：已取消 / 超时 / 支付失败、
     * 以及已全额退款的订单，券已退回，不再占用可提现额度；部分退款仍然占用。</p>
     *
     * @param merchantId 商户标识
     * @param userIds    用户标识集合
     * @return 每个用户被冻结的券抵扣金额
     */
    private Map<Long, BigDecimal> couponFrozenByUser(Long merchantId, Collection<Long> userIds) {
        if (merchantId == null || userIds == null || userIds.isEmpty() || couponDeductWithdrawable()) {
            return Collections.emptyMap();
        }
        List<PaymentOrder> orders = paymentOrderMapper.selectList(new LambdaQueryWrapper<PaymentOrder>()
                .select(PaymentOrder::getUserId, PaymentOrder::getDiscountAmount)
                .eq(PaymentOrder::getMerchantId, merchantId)
                .in(PaymentOrder::getUserId, userIds)
                .isNotNull(PaymentOrder::getDiscountAmount)
                .gt(PaymentOrder::getDiscountAmount, BigDecimal.ZERO)
                .notIn(PaymentOrder::getStatus,
                        OrderState.CANCELLED.name(), OrderState.TIMEOUT.name(), OrderState.FAILED.name())
                .and(w -> w.ne(PaymentOrder::getStatus, OrderState.REFUNDED.name())
                        .or().isNull(PaymentOrder::getPaidAmount)
                        .or().le(PaymentOrder::getPaidAmount, BigDecimal.ZERO)
                        .or().isNull(PaymentOrder::getRefundAmount)
                        .or().apply("pay_order_refund_amount < pay_order_paid_amount")));
        Map<Long, BigDecimal> sums = new HashMap<>();
        for (PaymentOrder order : orders) {
            if (order.getUserId() != null) {
                sums.merge(order.getUserId(), order.getDiscountAmount(), BigDecimal::add);
            }
        }
        return sums;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 冻结钱包账户
      *
      * @param id 标识
      */
    public void freeze(Long id) {
        WalletAccount account = walletAccountMapper.selectById(id);
        if (account == null) {
            throw new PaymentException("钱包账户不存在");
        }
        if (!Integer.valueOf(STATUS_ENABLED).equals(account.getStatus())) {
             // 规避 Converter 缺陷：状态为 int 类型常量，直接比较无需经过 Converter
            throw new PaymentException("钱包账户已冻结");
        }
        account.setStatus(0);
        walletAccountMapper.updateById(account);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
     /**
      * 解冻钱包账户
      *
      * @param id 标识
      */
    public void unfreeze(Long id) {
        WalletAccount account = walletAccountMapper.selectById(id);
        if (account == null) {
            throw new PaymentException("钱包账户不存在");
        }
        if (Integer.valueOf(STATUS_ENABLED).equals(account.getStatus())) {
             // 规避 Converter 缺陷：状态为 int 类型常量，直接比较无需经过 Converter
            throw new PaymentException("钱包账户已启用");
        }
        account.setStatus(STATUS_ENABLED);
        walletAccountMapper.updateById(account);
    }

    @Override
     /**
      * 获取账户流水日志
      * @param bizNo 字符串
      * @param bizType 字符串
      * @param merchantId 长整数
      * @param userId 长整数
      * @return 返回值
     */
    public WalletAccountLog getLog(String bizType, Long merchantId, Long userId, String bizNo) {
        LambdaQueryWrapper<WalletAccountLog> wrapper = new LambdaQueryWrapper<WalletAccountLog>()
                .eq(WalletAccountLog::getBizType, bizType)
                .eq(WalletAccountLog::getMerchantId, merchantId)
                .eq(WalletAccountLog::getBizNo, bizNo)
                .last("limit 1");
        if (userId != null) {
            wrapper.eq(WalletAccountLog::getUserId, userId);
        }
        return walletAccountLogMapper.selectOne(wrapper);
    }

    @Override
    public Page<WalletAccountLog> pageLogs(WalletLogQueryRequest request) {
        if (request == null) {
            throw new PaymentException("查询参数不能为空");
        }
        LambdaQueryWrapper<WalletAccountLog> wrapper = new LambdaQueryWrapper<WalletAccountLog>()
                .orderByDesc(WalletAccountLog::getCreatedAt)
                .orderByDesc(WalletAccountLog::getId);
        if (request.merchantId() != null) {
            wrapper.eq(WalletAccountLog::getMerchantId, request.merchantId());
        }
        if (request.userId() != null) {
            wrapper.eq(WalletAccountLog::getUserId, request.userId());
        }
        if (request.bizType() != null && !request.bizType().isEmpty()) {
            wrapper.eq(WalletAccountLog::getBizType, request.bizType());
        }
        if (request.bizNo() != null && !request.bizNo().isEmpty()) {
            wrapper.eq(WalletAccountLog::getBizNo, request.bizNo());
        }
        if (request.startTime() != null) {
            wrapper.ge(WalletAccountLog::getCreatedAt, request.startTime());
        }
        if (request.endTime() != null) {
            wrapper.le(WalletAccountLog::getCreatedAt, request.endTime());
        }
        return walletAccountLogMapper.selectPage(new Page<>(request.pageNum(), request.pageSize()), wrapper);
    }

     /**
      * 应用资金变更：乐观锁扣减或增加可用余额并落库流水
      * @param bizType 业务类型
      * @param bizNo 业务单号
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @param amount 金额
      * @param increase 是否增加余额
      * @param createIfAbsent 账户不存在时是否创建
      * @param operator 操作人
      * @param remark 备注
      * @return 变更后的钱包账户
      */
    private WalletAccount applyChange(String bizType,
                                      String bizNo,
                                      Long merchantId,
                                      Long userId,
                                      BigDecimal amount,
                                      boolean increase,
                                      boolean createIfAbsent,
                                      String operator,
                                      String remark) {
         /**
          * 校验参数
          * @param merchantId 商户标识
          * @param userId 用户标识
          * @param bizType 业务类型
          * @param bizNo 业务单号
          * @param amount 金额
          */
        validateArgs(merchantId, userId, bizType, bizNo, amount);
         /**
          * 校验商户已启用钱包
          * @param merchantId 商户标识
          */
        requireWalletEnabledMerchant(merchantId);

        // 幂等 + 账户级串行：同一业务单号只生效一次；不同业务单号在同一账户上顺序执行，
        // 避免余额 CAS 在高并发下互相抢占，把合法请求误判成失败。
        String idempotentKey = bizType + ":" + merchantId + ":" + userId + ":" + bizNo;
        WalletAccount applied = paymentIdempotentSupport.execute(
                "payment:wallet:idempotent",
                idempotentKey,
                () -> paymentLockSupport.execute(
                        "payment:wallet:account:" + merchantId + ":" + userId,
                        () -> doApplyChange(bizType, bizNo, merchantId, userId, amount, increase, createIfAbsent, operator, remark)));
        if (applied != null) {
            return applied;
        }
        // 同一业务单号已处理：返回当前余额，不重复记账
        return requireAccount(merchantId, userId, createIfAbsent);
    }

    /**
     * 真正执行余额变更；DB 日志作为跨实例幂等兜底，余额仍保留 CAS 防止跨实例并发。
     */
    private WalletAccount doApplyChange(String bizType,
                                        String bizNo,
                                        Long merchantId,
                                        Long userId,
                                        BigDecimal amount,
                                        boolean increase,
                                        boolean createIfAbsent,
                                        String operator,
                                        String remark) {
        WalletAccountLog existing = getLog(bizType, merchantId, userId, bizNo);
        if (existing != null) {
            return requireAccount(merchantId, userId, createIfAbsent);
        }
        WalletAccount account = requireAccount(merchantId, userId, createIfAbsent);
        ensureAccountEnabled(account);
        BigDecimal delta = scale(amount);

        // 原子更新余额：以库内当前值为准（available_balance = available_balance ± delta），
        // 不依赖读到的快照做 CAS；扣减时用 WHERE available_balance >= delta 保证不透支。
        // 这样避免同一事务内 MyBatis 一级缓存返回旧余额、导致并发下合法请求被误判失败，
        // 也不靠加大重试次数掩盖并发冲突。
        LambdaUpdateWrapper<WalletAccount> update = new LambdaUpdateWrapper<WalletAccount>()
                .eq(WalletAccount::getId, account.getId());
        if (increase) {
            update.setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance + " + delta.toPlainString());
        } else {
            update.setSql("pay_wallet_account_available_balance = pay_wallet_account_available_balance - " + delta.toPlainString())
                    .ge(WalletAccount::getAvailableBalance, delta);
        }
        int updated = walletAccountMapper.update(null, update);
        if (updated <= 0) {
            WalletAccount current = walletAccountMapper.selectById(account.getId());
            if (current == null) {
                throw new PaymentException("钱包账户不存在");
            }
            if (!increase && scale(current.getAvailableBalance()).compareTo(delta) < 0) {
                throw new PaymentException("钱包余额不足");
            }
            throw new PaymentException("钱包余额更新失败，请稍后重试");
        }

        // update 会刷新一级缓存，selectById 取到更新后的真实余额用于写流水。
        WalletAccount latest = walletAccountMapper.selectById(account.getId());
        BigDecimal after = scale(latest.getAvailableBalance());
        BigDecimal before = increase ? after.subtract(delta) : after.add(delta);

        WalletAccountLog log = new WalletAccountLog();
        log.setMerchantId(merchantId);
        log.setUserId(userId);
        log.setBizType(bizType);
        log.setBizNo(bizNo);
        log.setChangeType(increase ? "IN" : "OUT");
        log.setChangeAmount(delta);
        log.setBalanceBefore(before);
        log.setBalanceAfter(after);
        log.setOperator(StringUtils.hasText(operator) ? operator : "system");
        log.setRemark(remark);
        walletAccountLogMapper.insert(log);

        return latest;
    }

     /**
      * 获取或创建钱包账户
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @param createIfAbsent 不存在时是否创建
      * @return 获取到的钱包账户
      */
    private WalletAccount requireAccount(Long merchantId, Long userId, boolean createIfAbsent) {
        WalletAccount account = findAccount(merchantId, userId);
        if (account != null) {
            return account;
        }
        if (!createIfAbsent) {
            throw new PaymentException("钱包账户不存在");
        }

         /**
          * 校验商户已启用钱包
          * @param merchantId 商户标识
          */
        requireWalletEnabledMerchant(merchantId);
        WalletAccount created = new WalletAccount();
        created.setMerchantId(merchantId);
        created.setUserId(userId);
        created.setAvailableBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setFrozenBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setStatus(STATUS_ENABLED);
        walletAccountMapper.insert(created);
        return walletAccountMapper.selectById(created.getId());
    }

     /**
      * 按商户与用户查询钱包账户
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @return 查询到的钱包账户
      */
    private WalletAccount findAccount(Long merchantId, Long userId) {
        if (merchantId == null || userId == null) {
            return null;
        }
        return walletAccountMapper.selectOne(new LambdaQueryWrapper<WalletAccount>()
                .eq(WalletAccount::getMerchantId, merchantId)
                .eq(WalletAccount::getUserId, userId)
                .last("limit 1"));
    }

     /**
      * 校验资金操作入参
      *
      * @param merchantId 商户标识
      * @param userId 用户标识
      * @param bizType 业务类型
      * @param bizNo 业务单号
      * @param amount 金额
      */
    private void validateArgs(Long merchantId, Long userId, String bizType, String bizNo, BigDecimal amount) {
        if (merchantId == null) {
            throw new PaymentException("商户ID不能为空");
        }
        if (userId == null) {
            throw new PaymentException("用户ID不能为空");
        }
        if (!StringUtils.hasText(bizType) || !StringUtils.hasText(bizNo)) {
            throw new PaymentException("钱包业务标识不能为空");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new PaymentException("钱包金额必须大于零");
        }
    }

     /**
      * 校验钱包账户已启用
      *
      * @param account 账户
      */
    private void ensureAccountEnabled(WalletAccount account) {
        if (account == null || !Integer.valueOf(STATUS_ENABLED).equals(account.getStatus())) {
             // 规避 Converter 缺陷：状态为 int 类型常量，直接比较无需经过 Converter
            throw new PaymentException("钱包账户未启用");
        }
    }

     /**
      * 校验商户已启用钱包能力
      *
      * @param merchantId 商户标识
      */
    private void requireWalletEnabledMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new PaymentException("商户不存在");
        }
        if (!MerchantStatus.ACTIVE.getCode().equals(merchant.getStatus())) {
            throw new PaymentException("商户未激活");
        }
        if (!Boolean.TRUE.equals(merchant.getPaymentWalletEnabled())) {
            throw new PaymentException("商户未启用钱包功能");
        }
    }

     /**
      * 金额统一保留两位小数
      * @param value 金额
      * @return 返回值
     */
    private BigDecimal scale(BigDecimal value) {
        return value == null ? zeroAmount() : value.setScale(2, RoundingMode.HALF_UP);
    }

     /**
      * 零金额
      * @return 返回值
     */
    private BigDecimal zeroAmount() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

     /**
      * 生成业务单号
      * @param prefix 前缀
      * @return 返回值
     */
    private String generateBizNo(String prefix) {
        return IdUtils.createOrderNo(prefix);
    }

     /**
      * 转换为视图对象
      *
      * @param account 账户
      * @return 转换后的账户视图对象
      */
    private WalletAccountVO toVO(WalletAccount account) {
        return new WalletAccountVO(
                account.getId(),
                account.getMerchantId(),
                account.getUserId(),
                account.getAvailableBalance(),
                account.getFrozenBalance(),
                account.getStatus(),
                account.getCreatedAt(),
                account.getUpdatedAt());
    }
}
