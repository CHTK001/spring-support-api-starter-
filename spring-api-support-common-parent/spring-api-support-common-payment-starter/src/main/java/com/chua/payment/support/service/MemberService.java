package com.chua.payment.support.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.MemberOpenDTO;
import com.chua.payment.support.dto.MemberOpenPayDTO;
import com.chua.payment.support.dto.MemberPlanDTO;
import com.chua.payment.support.vo.MemberDiscountPreviewVO;
import com.chua.payment.support.vo.MemberOrderVO;
import com.chua.payment.support.vo.MemberPlanVO;
import com.chua.payment.support.vo.MemberUserVO;

import java.math.BigDecimal;
import java.util.List;

/**
 * 会员服务门面：套餐管理、开通下单、支付收口、用户会员查询与折扣试算。
 *
 * <p>业务口径唯一来源：本门面负责重复购买判定（读全局配置）、续期叠加与时间轮注册；
 * 普通支付订单仍走 {@code PaymentOrderService}，会员开通订单独立建单、支付成功后回调本门面开通。</p>
 *
 * @author CH
 * @since 4.0.0
 */
public interface MemberService {

    /**
     * 创建会员套餐。
     *
     * @param dto 套餐参数
     * @return 创建后的套餐视图
     */
    MemberPlanVO createPlan(MemberPlanDTO dto);

    /**
     * 更新会员套餐。已被开通订单引用的套餐只允许改名称、描述、权益、排序、备注与启停。
     *
     * @param id  套餐ID
     * @param dto 套餐参数
     * @return 更新后的套餐视图
     */
    MemberPlanVO updatePlan(Long id, MemberPlanDTO dto);

    /**
     * 删除会员套餐（逻辑删除）。已被开通订单引用时拒绝，只能停用。
     *
     * @param id 套餐ID
     * @return 是否删除成功
     */
    boolean deletePlan(Long id);

    /**
     * 查询会员套餐详情。
     *
     * @param id 套餐ID
     * @return 套餐视图
     */
    MemberPlanVO getPlan(Long id);

    /**
     * 分页查询会员套餐。
     *
     * @param pageNum    页码（从1开始）
     * @param pageSize   每页条数
     * @param merchantId 商户ID（null=全部）
     * @param name       名称关键字（null=不按名称过滤）
     * @param status     状态（null=全部）
     * @return 套餐分页
     */
    Page<MemberPlanVO> pagePlans(int pageNum, int pageSize, Long merchantId, String name, String status);

    /**
     * 创建会员开通订单（待支付）。全局开关不允许重复购买且用户该套餐仍有效时直接拒绝。
     *
     * @param dto 开通参数
     * @return 开通订单视图
     */
    MemberOrderVO createOpenOrder(MemberOpenDTO dto);

    /**
     * 开通订单支付收口（幂等）：置已开通并开通/续期用户会员，重复调用直接回读。
     *
     * @param orderId 开通订单ID
     * @param dto     实付与关联支付单信息
     * @return 开通订单视图
     */
    MemberOrderVO payOpenOrder(Long orderId, MemberOpenPayDTO dto);

    /**
     * 按关联支付订单号收口（普通支付链路回调时使用）。
     *
     * @param payOrderNo 关联支付订单号
     * @param dto        实付与第三方单号信息
     * @return 开通订单视图
     */
    MemberOrderVO payOpenOrderByPayNo(String payOrderNo, MemberOpenPayDTO dto);

    /**
     * 取消待支付开通订单。
     *
     * @param orderId 开通订单ID
     * @return 是否取消成功
     */
    boolean cancelOpenOrder(Long orderId);

    /**
     * 查询开通订单详情。
     *
     * @param id 开通订单ID
     * @return 开通订单视图
     */
    MemberOrderVO getOpenOrder(Long id);

    /**
     * 分页查询开通订单。
     *
     * @param pageNum    页码（从1开始）
     * @param pageSize   每页条数
     * @param merchantId 商户ID（null=全部）
     * @param userId     用户ID（null=全部）
     * @param status     状态（null=全部）
     * @return 开通订单分页
     */
    Page<MemberOrderVO> pageOpenOrders(int pageNum, int pageSize, Long merchantId, Long userId, String status);

    /**
     * 查询用户当前有效会员（未过期）。无有效会员返回 {@code null}。
     *
     * @param merchantId 商户ID
     * @param userId     用户ID
     * @return 有效会员视图或 null
     */
    MemberUserVO getActiveMember(Long merchantId, Long userId);

    /**
     * 查询用户全部会员行（按到期时间倒序）。
     *
     * @param merchantId 商户ID
     * @param userId     用户ID
     * @return 会员行列表
     */
    List<MemberUserVO> listUserMembers(Long merchantId, Long userId);

    /**
     * 会员折扣试算（只读）：按渠道支持、适用范围与有效会员命中最低折扣率套餐。
     *
     * @param merchantId   商户ID
     * @param userId       用户ID
     * @param productId    商品ID（null 表示不限商品）
     * @param channelType  渠道类型（null 表示不限渠道）
     * @param originalAmount 原价
     * @return 折扣预览
     */
    MemberDiscountPreviewVO previewDiscount(Long merchantId, Long userId, Long productId,
                                            String channelType, BigDecimal originalAmount);

    /**
     * 会员折扣试算（多商品逐行）：对每一行按其商品ID独立命中适用范围，
     * 命中行按套餐折扣率折后，未命中行保持原价；返回汇总预览（折后合计与总优惠）。
     *
     * @param merchantId   商户ID
     * @param userId       用户ID
     * @param productIds   与 {@code lineAmounts} 等长同序的商品ID列表（元素可空）
     * @param channelType  渠道类型（null 表示不限渠道）
     * @param lineAmounts  各行金额（券抵扣后的行金额口径，与汇总入参同源逐行传入）
     * @return 汇总折扣预览（originalAmount 为各行金额合计）
     */
    MemberDiscountPreviewVO previewDiscountLines(Long merchantId, Long userId, List<Long> productIds,
                                                 String channelType, List<BigDecimal> lineAmounts);

    /**
     * 把指定用户会员置为已过期（时间轮到期回调与扫描兜底共用，幂等）。
     *
     * @param memberUserId 用户会员ID
     * @return 是否发生状态翻转
     */
    boolean expireMemberUser(Long memberUserId);
}
