package com.chua.payment.support.rpc.client;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.UserOrderQueryRequest;
import com.chua.payment.support.dto.UserTransactionQueryRequest;
import com.chua.payment.support.entity.TransactionRecord;
import com.chua.payment.support.vo.OrderStateLogVO;
import com.chua.payment.support.vo.OrderVO;

import java.util.List;

/**
 * 面向客户端（手机端 / 三方接入）的支付查询 RPC 契约。
 *
 * <p><b>只读</b>：订单、订单状态日志、交易流水。写操作（下单、退款、取消）不在此契约，
 * 仍走 HTTP 管理面或 {@link com.chua.payment.support.rpc.PaymentOrderRpcService}。</p>
 *
 * <p>身份口径：RPC 没有浏览器会话，用户身份由调用方显式传入 {@code userId}
 * （手机端由 BFF 从登录态解析、三方由自己的授权映射得到）。因此本契约对应的
 * JSON-RPC 端口<b>只应部署在内网或在网关后面</b>；需要额外凭据时，在实现类上用
 * {@code @RpcService(token = "...")} 打开 {@code X-RPC-Token} 头校验。</p>
 *
 * <h2>消费方用法</h2>
 * <pre>{@code
 * @RpcResource(version = "1.0.0", degrade = "springbean")
 * private UserPaymentRpcService userPaymentRpcService;
 *
 * Page<OrderVO> mine = userPaymentRpcService.pageOrders(
 *         new UserOrderQueryRequest(userId, 1, 10, null, "PAID"));
 * }</pre>
 *
 * @author CH
 * @since 4.0.0.51
 */
public interface UserPaymentRpcService {

    /**
     * 分页查询某个用户的订单。
     *
     * @param request 查询参数（{@code userId} 必填；支持订单号与状态筛选）
     * @return 订单分页
     */
    Page<OrderVO> pageOrders(UserOrderQueryRequest request);

    /**
     * 查询某个用户的订单详情。
     *
     * @param userId  用户标识（必填，用于归属校验）
     * @param orderId 订单标识
     * @return 订单详情
     */
    OrderVO getOrder(Long userId, Long orderId);

    /**
     * 查询某个用户的订单状态流转日志。
     *
     * @param userId  用户标识（必填，用于归属校验）
     * @param orderId 订单标识
     * @return 状态日志（按时间升序）
     */
    List<OrderStateLogVO> listOrderLogs(Long userId, Long orderId);

    /**
     * 分页查询某个用户的交易流水。
     *
     * @param request 查询参数（{@code userId} 必填）
     * @return 交易流水分页
     */
    Page<TransactionRecord> pageTransactions(UserTransactionQueryRequest request);
}
