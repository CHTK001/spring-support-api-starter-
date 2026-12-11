package com.chua.payment.support.controller.external;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.channel.WithdrawRequest;
import com.chua.payment.support.dto.CreateApprovalDTO;
import com.chua.payment.support.dto.WalletCancelWithdrawRequest;
import com.chua.payment.support.dto.WalletLogQueryRequest;
import com.chua.payment.support.dto.WalletOrderQueryRequest;
import com.chua.payment.support.dto.WalletTransferOpDTO;
import com.chua.payment.support.dto.WalletTransferDTO;
import com.chua.payment.support.dto.WalletWithdrawDTO;
import com.chua.payment.support.entity.WalletAccountLog;
import com.chua.payment.support.entity.WalletOrder;
import com.chua.payment.support.entity.WalletWithdrawApproval;
import com.chua.payment.support.enums.WithdrawMode;
import com.chua.payment.support.service.PaymentGlobalConfigService;
import com.chua.payment.support.service.WalletAccountService;
import com.chua.payment.support.service.WalletLimitService;
import com.chua.payment.support.service.WalletOrderService;
import com.chua.payment.support.service.WalletWithdrawApprovalService;
import com.chua.payment.support.support.PaymentAccountPrincipalResolver;
import com.chua.payment.support.vo.WalletAccountVO;
import com.chua.payment.support.vo.WithdrawConfigVO;
import com.chua.payment.support.vo.WithdrawLimits;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import com.chua.common.support.utils.IdUtils;

/**
   * 当前用户钱包自助 API
   * <p>所有接口均校验当前用户身份，userId 从认证上下文获取，不允许客户端传入。
   *
   * @author CH
   * @since 4.0.0
   */
@RestController
@RequestMapping("/account/wallet")
@RequiredArgsConstructor
public class CurrentAccountWalletController {

      /**
       * 钱包账户服务
       */
    private final WalletAccountService walletAccountService;
      /**
       * 钱包订单服务
       */
    private final WalletOrderService walletOrderService;
      /**
       * 钱包提现审批服务
       */
    private final WalletWithdrawApprovalService walletWithdrawApprovalService;
      /**
       * 登录主体解析器
       */
    private final PaymentAccountPrincipalResolver principalResolver;
    /**
     * 支付全局配置服务（提现模式与全局兜底限额）
     */
    private final PaymentGlobalConfigService paymentGlobalConfigService;
    /**
     * 钱包限额服务（生效提现限额）
     */
    private final WalletLimitService walletLimitService;

    @GetMapping
      /**
       * 获取钱包
       * @param request 请求
       * @param merchantId merchantid
       * @return 钱包账户信息
       */
    public ReturnResult<WalletAccountVO> getWallet(HttpServletRequest request,
                                             @RequestParam Long merchantId) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }
        return ReturnResult.ok(walletAccountService.getAccount(merchantId, userId));
    }

    @GetMapping("/log/page")
      /**
       * 流水列表
       * @param request 请求
       * @param pageNum pagenum
       * @param pageSize page大小
       * @param merchantId merchantid
       * @param bizType 业务类型
       * @param bizNo 业务单号
       * @return 流水分页结果
       */
    public ReturnPageResult<WalletAccountLog> listLogs(HttpServletRequest request,
                                                         @RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         @RequestParam Long merchantId,
                                                         @RequestParam(required = false) String bizType,
                                                         @RequestParam(required = false) String bizNo) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnPageResult.error("未获取到当前账户");
        }
        Page<WalletAccountLog> page = walletAccountService.pageLogs(new WalletLogQueryRequest(pageNum, pageSize, merchantId, userId
            , bizType, bizNo, null, null));
        return PageResultUtils.ok(page);
    }

    @GetMapping("/order/page")
      /**
       * 订单列表
       * @param request 请求
       * @param pageNum pagenum
       * @param pageSize page大小
       * @param merchantId merchantid
       * @param orderType 订单类型
       * @param status 状态
       * @return 订单分页结果
       */
    public ReturnPageResult<WalletOrder> listOrders(HttpServletRequest request,
                                                      @RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      @RequestParam Long merchantId,
                                                      @RequestParam(required = false) String orderType,
                                                      @RequestParam(required = false) String status) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnPageResult.error("未获取到当前账户");
        }
        Page<WalletOrder> page = walletOrderService.page(new WalletOrderQueryRequest(pageNum, pageSize, merchantId, userId, orderType, status));
        return PageResultUtils.ok(page);
    }

    @GetMapping("/withdraw-config")
      /**
       * 当前账户的提现配置（模式、生效限额、可提现余额）
       * @param request 请求
       * @param merchantId 商户标识
       * @return 提现配置
      */
    public ReturnResult<WithdrawConfigVO> withdrawConfig(HttpServletRequest request,
                                                         @RequestParam Long merchantId) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }
        WalletAccountVO account = walletAccountService.getAccount(merchantId, userId);
        BigDecimal couponFrozen = walletAccountService.couponFrozenAmount(merchantId, userId);
        BigDecimal withdrawable = account.availableBalance().subtract(couponFrozen)
                .max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        WithdrawLimits limits = walletLimitService.resolveWithdrawLimits(merchantId);
        WithdrawMode mode = WithdrawMode.parse(paymentGlobalConfigService.getConfigEntity().getWithdrawMode());
        return ReturnResult.ok(new WithdrawConfigVO(mode.name(), limits.singleLimit(), limits.dailyLimit(),
                account.availableBalance().setScale(2, RoundingMode.HALF_UP),
                couponFrozen.setScale(2, RoundingMode.HALF_UP), withdrawable));
    }

    @GetMapping("/withdraw/page")
      /**
       * 我的提现申请（仅当前登录用户，用户端自助）
       * @param request 请求
       * @param pageNum 页码
       * @param pageSize 每页条数
       * @param status 审批状态（可空）
       * @return 提现申请分页
      */
    public ReturnPageResult<WalletWithdrawApproval> myWithdrawPage(HttpServletRequest request,
                                                                   @RequestParam(defaultValue = "1") int pageNum,
                                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                                   @RequestParam(required = false) String status) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnPageResult.error("未获取到当前账户");
        }
        Page<WalletWithdrawApproval> page = walletWithdrawApprovalService
                .pageApprovalsOfUser(pageNum, pageSize, status, userId);
        return PageResultUtils.ok(page);
    }

    @PostMapping("/withdraw")
      /**
       * 提现
       * @param request 请求
       * @param dto dto
       * @return 提现审批记录
       */
    public ReturnResult<WalletWithdrawApproval> withdraw(HttpServletRequest request,
                                                    @RequestBody WalletWithdrawDTO dto) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }
        if (dto.merchantId() == null) {
            return ReturnResult.error("商户ID不能为空");
        }
        if (dto.amount() == null || dto.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return ReturnResult.error("提现金额必须大于0");
        }
        if (!StringUtils.hasText(dto.bankAccount())) {
            return ReturnResult.error("银行账号不能为空");
        }

          // 强校验：用户标识与操作者强制等于当前用户（record 不可变，下方重建实例覆盖）

          // 可提现额度 = 可用余额 - 券抵扣冻结（券抵扣部分默认不可提现，口径与账户列表一致）
        BigDecimal couponFrozen = walletAccountService.couponFrozenAmount(dto.merchantId(), userId);
        WalletAccountVO account = walletAccountService.getAccount(dto.merchantId(), userId);
        BigDecimal maxWithdrawable = account.availableBalance().subtract(couponFrozen);
        if (maxWithdrawable.compareTo(BigDecimal.ZERO) < 0) {
            maxWithdrawable = BigDecimal.ZERO;
        }

          // 提现模式：CUSTOM 仅自定义额度 / FULL 仅全额 / BOTH 两者都可（默认）
        WithdrawMode withdrawMode = WithdrawMode.parse(
                paymentGlobalConfigService.getConfigEntity().getWithdrawMode());
        if (withdrawMode == WithdrawMode.FULL && dto.amount().compareTo(maxWithdrawable) != 0) {
            return ReturnResult.error("全局配置为仅全额提现，请提取全部可提现金额："
                    + maxWithdrawable.setScale(2, RoundingMode.HALF_UP));
        }
        if (dto.amount().compareTo(maxWithdrawable) > 0) {
            String reason = couponFrozen.signum() > 0
                    ? "优惠券抵扣部分不可提现，可提现金额为：" : "提现金额超过可提现余额：";
            return ReturnResult.error(reason + maxWithdrawable.setScale(2, RoundingMode.HALF_UP));
        }

          // 生成提现流水号
        String withdrawNo = IdUtils.createOrderNo("WDW");
        WalletWithdrawDTO effectiveDto = new WalletWithdrawDTO(
                dto.merchantId(), userId, withdrawNo, dto.notifyUrl(), dto.amount(),
                dto.bankAccount(), dto.bankName(), dto.accountName(), String.valueOf(userId), dto.remark());

          // 冻结余额（frozen 可用）
        walletAccountService.freezeForWithdraw(effectiveDto);

          // 创建提现审批记录（PENDING），不再直接创建订单
        WalletWithdrawApproval approval = walletWithdrawApprovalService.createApproval(
                new CreateApprovalDTO(
                        dto.merchantId(), userId, dto.amount(),
                        dto.bankAccount(), dto.bankName(), dto.accountName(),
                        withdrawNo, dto.remark()));

        return ReturnResult.ok(approval);
    }

      /**
       * 用户主动取消提现申请（仅 PENDING 状态可取消）
       *
       * @param approvalId 审批标识
       * @param reason 取消原因
       * @param request 请求
       * @return 取消结果
       */
    @PostMapping("/withdraw/{approvalId}/cancel")
    public ReturnResult<Void> cancelWithdraw(@PathVariable Long approvalId,
                                       @RequestParam(required = false) String reason,
                                       HttpServletRequest request) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }

        WalletWithdrawApproval approval = walletWithdrawApprovalService.getById(approvalId);
        if (!userId.equals(approval.getUserId())) {
            return ReturnResult.error("403", "只能取消自己的提现申请");
        }
        if (!"PENDING".equals(approval.getStatus())) {
            return ReturnResult.error("仅待审批的提现可以取消");
        }

          // 解冻余额（frozen 可用）
        walletAccountService.cancelWithdraw(new WalletCancelWithdrawRequest(
                approval.getMerchantId(), approval.getUserId(),
                approval.getWithdrawNo(), approval.getAmount(), reason));

          // 标记审批为已拒绝（用户主动取消）
        walletWithdrawApprovalService.reject(approvalId, String.valueOf(userId),
                "用户主动取消" + (StringUtils.hasText(reason) ? ": " + reason : ""));

        return ReturnResult.ok();
    }

    @PostMapping("/transfer")
      /**
       * 转账
       * @param request 请求
       * @param dto dto
       * @return 转账结果
       */
    public ReturnResult<Void> transfer(HttpServletRequest request,
                                 @RequestBody WalletTransferDTO dto) {
        Long userId = principalResolver.resolveUserId(request);
        if (userId == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }
        if (dto.merchantId() == null) {
            return ReturnResult.error("商户ID不能为空");
        }
        if (dto.toUserId() == null) {
            return ReturnResult.error("转入用户不能为空");
        }
        if (dto.amount() == null || dto.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return ReturnResult.error("转账金额必须大于0");
        }
        if (userId.equals(dto.toUserId())) {
            return ReturnResult.error("不能转账给自己");
        }

          // 强校验：从用户标识推导操作者，强制等于当前用户
        String transferNo = IdUtils.createOrderNo("TRF");

        walletAccountService.transfer(new WalletTransferOpDTO(
                dto.merchantId(), userId, dto.toUserId(),
                dto.amount(), transferNo, String.valueOf(userId), dto.remark()));
        return ReturnResult.ok();
    }
}
