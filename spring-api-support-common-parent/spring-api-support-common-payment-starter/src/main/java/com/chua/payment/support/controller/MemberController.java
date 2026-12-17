package com.chua.payment.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.payment.support.dto.MemberDiscountLinesPreviewDTO;
import com.chua.payment.support.dto.MemberOpenDTO;
import com.chua.payment.support.dto.MemberOpenPayDTO;
import com.chua.payment.support.dto.MemberPlanDTO;
import com.chua.payment.support.service.MemberService;
import com.chua.payment.support.support.PaymentAccountPrincipalResolver;
import com.chua.payment.support.vo.MemberDiscountLinesPreviewVO;
import com.chua.payment.support.vo.MemberDiscountPreviewVO;
import com.chua.payment.support.vo.MemberOrderVO;
import com.chua.payment.support.vo.MemberPlanVO;
import com.chua.payment.support.vo.MemberUserVO;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.oauth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

/**
 * 会员控制器：套餐管理、开通下单与支付收口、用户会员与折扣试算。
 *
 * @author CH
 * @since 4.0.0
 */
@Tag(name = "会员管理", description = "会员套餐、开通订单、用户会员与商品折扣试算")
@RestController
@RequestMapping("/member")
@RequiredArgsConstructor
@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
public class MemberController {

    /**
     * 会员服务
     */
    private final MemberService memberService;
    /**
     * Principal解析器
     */
    private final PaymentAccountPrincipalResolver principalResolver;

    @Operation(summary = "创建会员套餐")
    @PostMapping("/plan")
    public ReturnResult<MemberPlanVO> createPlan(@RequestBody MemberPlanDTO dto, HttpServletRequest request) {
        ReturnResult<MemberPlanVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.createPlan(dto));
    }

    @Operation(summary = "更新会员套餐")
    @PutMapping("/plan/{id}")
    public ReturnResult<MemberPlanVO> updatePlan(@PathVariable Long id, @RequestBody MemberPlanDTO dto,
                                                 HttpServletRequest request) {
        ReturnResult<MemberPlanVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.updatePlan(id, dto));
    }

    @Operation(summary = "删除会员套餐")
    @DeleteMapping("/plan/{id}")
    public ReturnResult<Boolean> deletePlan(@PathVariable Long id, HttpServletRequest request) {
        ReturnResult<Boolean> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.deletePlan(id));
    }

    @Operation(summary = "查询会员套餐详情")
    @GetMapping("/plan/{id}")
    public ReturnResult<MemberPlanVO> getPlan(@PathVariable Long id, HttpServletRequest request) {
        ReturnResult<MemberPlanVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.getPlan(id));
    }

    @Operation(summary = "分页查询会员套餐")
    @GetMapping("/plan/page")
    public ReturnPageResult<MemberPlanVO> pagePlans(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    @RequestParam(required = false) Long merchantId,
                                                    @RequestParam(required = false) String name,
                                                    @RequestParam(required = false) String status,
                                                    HttpServletRequest request) {
        ReturnPageResult<MemberPlanVO> denied = denyPageIfNecessary(request);
        if (denied != null) {
            return denied;
        }
        return PageResultUtils.ok(memberService.pagePlans(pageNum, pageSize, merchantId, name, status));
    }

    @Operation(summary = "创建会员开通订单")
    @PostMapping("/open-order")
    public ReturnResult<MemberOrderVO> createOpenOrder(@RequestBody MemberOpenDTO dto, HttpServletRequest request) {
        ReturnResult<MemberOrderVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.createOpenOrder(dto));
    }

    @Operation(summary = "会员开通订单支付收口")
    @PostMapping("/open-order/{id}/pay")
    public ReturnResult<MemberOrderVO> payOpenOrder(@PathVariable Long id, @RequestBody(required = false) MemberOpenPayDTO dto,
                                                    HttpServletRequest request) {
        ReturnResult<MemberOrderVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.payOpenOrder(id, dto));
    }

    @Operation(summary = "按关联支付订单号收口会员开通订单")
    @PostMapping("/open-order/by-pay-no/{payOrderNo}")
    public ReturnResult<MemberOrderVO> payOpenOrderByPayNo(@PathVariable String payOrderNo, @RequestBody(required = false) MemberOpenPayDTO dto,
                                                          HttpServletRequest request) {
        ReturnResult<MemberOrderVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.payOpenOrderByPayNo(payOrderNo, dto));
    }

    @Operation(summary = "取消会员开通订单")
    @PostMapping("/open-order/{id}/cancel")
    public ReturnResult<Boolean> cancelOpenOrder(@PathVariable Long id, HttpServletRequest request) {
        ReturnResult<Boolean> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.cancelOpenOrder(id));
    }

    @Operation(summary = "查询会员开通订单详情")
    @GetMapping("/open-order/{id}")
    public ReturnResult<MemberOrderVO> getOpenOrder(@PathVariable Long id, HttpServletRequest request) {
        ReturnResult<MemberOrderVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.getOpenOrder(id));
    }

    @Operation(summary = "分页查询会员开通订单")
    @GetMapping("/open-order/page")
    public ReturnPageResult<MemberOrderVO> pageOpenOrders(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "10") int pageSize,
                                                          @RequestParam(required = false) Long merchantId,
                                                          @RequestParam(required = false) Long userId,
                                                          @RequestParam(required = false) String status,
                                                          HttpServletRequest request) {
        ReturnPageResult<MemberOrderVO> denied = denyPageIfNecessary(request);
        if (denied != null) {
            return denied;
        }
        return PageResultUtils.ok(memberService.pageOpenOrders(pageNum, pageSize, merchantId, userId, status));
    }

    @Operation(summary = "查询用户当前有效会员")
    @GetMapping("/user/active")
    public ReturnResult<MemberUserVO> getActiveMember(@RequestParam Long merchantId, @RequestParam Long userId,
                                                      HttpServletRequest request) {
        ReturnResult<MemberUserVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.getActiveMember(merchantId, userId));
    }

    @Operation(summary = "查询用户全部会员行")
    @GetMapping("/user/list")
    public ReturnResult<List<MemberUserVO>> listUserMembers(@RequestParam Long merchantId, @RequestParam Long userId,
                                                           HttpServletRequest request) {
        ReturnResult<List<MemberUserVO>> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.listUserMembers(merchantId, userId));
    }

    @Operation(summary = "会员折扣试算")
    @GetMapping("/discount-preview")
    public ReturnResult<MemberDiscountPreviewVO> previewDiscount(@RequestParam Long merchantId, @RequestParam Long userId,
                                                                 @RequestParam(required = false) Long productId,
                                                                 @RequestParam(required = false) String channelType,
                                                                 @RequestParam BigDecimal originalAmount,
                                                                 HttpServletRequest request) {
        ReturnResult<MemberDiscountPreviewVO> denied = denyIfNecessary(request);
        return denied != null ? denied : ReturnResult.ok(memberService.previewDiscount(merchantId, userId, productId, channelType, originalAmount));
    }

    @Operation(summary = "会员折扣多行试算（与普通下单多商品明细同口径）")
    @PostMapping("/discount-preview/lines")
    public ReturnResult<MemberDiscountLinesPreviewVO> previewDiscountLines(@RequestBody MemberDiscountLinesPreviewDTO dto,
                                                                           HttpServletRequest request) {
        ReturnResult<MemberDiscountLinesPreviewVO> denied = denyIfNecessary(request);
        if (denied != null) {
            return denied;
        }
        if (dto == null || dto.merchantId() == null || dto.userId() == null || dto.items() == null || dto.items().isEmpty()) {
            return ReturnResult.error("400", "多行试算须提供商户、用户与至少一行明细");
        }
        java.util.List<Long> productIds = new java.util.ArrayList<>();
        java.util.List<BigDecimal> amounts = new java.util.ArrayList<>();
        for (MemberDiscountLinesPreviewDTO.Item item : dto.items()) {
            if (item == null || item.amount() == null || item.amount().compareTo(BigDecimal.ZERO) < 0) {
                return ReturnResult.error("400", "试算明细金额不能为负数");
            }
            productIds.add(item.productId());
            amounts.add(item.amount());
        }
        MemberDiscountPreviewVO summary = memberService.previewDiscountLines(
                dto.merchantId(), dto.userId(), productIds, dto.channelType(), amounts);
        java.util.List<MemberDiscountLinesPreviewVO.Line> lines = new java.util.ArrayList<>();
        for (int i = 0; i < dto.items().size(); i++) {
            MemberDiscountPreviewVO linePreview = memberService.previewDiscount(
                    dto.merchantId(), dto.userId(), productIds.get(i), dto.channelType(), amounts.get(i));
            BigDecimal lineDiscount = linePreview != null && linePreview.discountAmount() != null
                    ? linePreview.discountAmount() : BigDecimal.ZERO;
            BigDecimal linePayable = amounts.get(i).subtract(lineDiscount).max(BigDecimal.ZERO);
            boolean matched = Boolean.TRUE.equals(linePreview != null ? linePreview.memberActive() : null)
                    && lineDiscount.compareTo(BigDecimal.ZERO) > 0;
            lines.add(new MemberDiscountLinesPreviewVO.Line(productIds.get(i), amounts.get(i), linePayable, lineDiscount, matched));
        }
        return ReturnResult.ok(new MemberDiscountLinesPreviewVO(
                summary.memberActive(), summary.planId(), summary.planName(), summary.discountRate(),
                summary.originalAmount(), summary.payableAmount(), summary.discountAmount(), lines));
    }

    /**
     * 权限校验（非管理员请求直接拒绝）
     *
     * @param request 请求
     * @return 拒绝响应；校验通过返回 {@code null}
     */
    private <T> ReturnResult<T> denyIfNecessary(HttpServletRequest request) {
        CurrentUser userResume = principalResolver.resolve(request);
        if (userResume == null) {
            return ReturnResult.error("401", "未获取到当前账户");
        }
        if (!principalResolver.isAdmin(userResume)) {
            return ReturnResult.error("403", "仅超管和管理员可访问");
        }
        return null;
    }

    /**
     * 分页接口权限校验（非管理员请求直接拒绝）
     *
     * @param request 请求
     * @return 拒绝响应；校验通过返回 {@code null}
     */
    private <T> ReturnPageResult<T> denyPageIfNecessary(HttpServletRequest request) {
        CurrentUser userResume = principalResolver.resolve(request);
        if (userResume == null) {
            return ReturnPageResult.error("未获取到当前账户");
        }
        if (!principalResolver.isAdmin(userResume)) {
            return ReturnPageResult.error("仅超管和管理员可访问");
        }
        return null;
    }
}
