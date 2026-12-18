package com.chua.payment.support.rpc.client;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.common.support.network.rpc.RpcService;
import com.chua.payment.support.dto.UserOrderQueryRequest;
import com.chua.payment.support.dto.UserTransactionQueryRequest;
import com.chua.payment.support.entity.TransactionRecord;
import com.chua.payment.support.service.AccountPaymentQueryService;
import com.chua.payment.support.vo.OrderStateLogVO;
import com.chua.payment.support.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 客户端支付查询 RPC 的实现：全部委托 {@link AccountPaymentQueryService}（与 HTTP
 * `/account/orders` 同一套按用户维度的查询），本类只做参数归一与身份必填校验。
 *
 * <p>包路径刻意放在 {@code rpc.client}：宿主用 {@code plugin.rpc.scan} 只扫这个包，
 * 从而只导出「客户端只读查询」，不带出 {@code rpc} 包下的下单/退款/转账等写契约。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Service
@RequiredArgsConstructor
@RpcService(interfaceClass = UserPaymentRpcService.class, version = "1.0.0")
public class UserPaymentRpcServiceImpl implements UserPaymentRpcService {

    /**
     * 单页最大条数（防止远程调用方拉全表）
     */
    private static final int MAX_PAGE_SIZE = 100;

    private final AccountPaymentQueryService accountPaymentQueryService;

    @Override
    public Page<OrderVO> pageOrders(UserOrderQueryRequest request) {
        UserOrderQueryRequest normalized = new UserOrderQueryRequest(
                requireUserId(request == null ? null : request.userId()),
                normalizePage(request == null ? 0 : request.page()),
                normalizeSize(request == null ? 0 : request.size()),
                request == null ? null : request.orderNo(),
                request == null ? null : request.status());
        return accountPaymentQueryService.listOrdersByUser(normalized);
    }

    @Override
    public OrderVO getOrder(Long userId, Long orderId) {
        return accountPaymentQueryService.getOrderByUser(requireUserId(userId), orderId);
    }

    @Override
    public List<OrderStateLogVO> listOrderLogs(Long userId, Long orderId) {
        return accountPaymentQueryService.listOrderLogsByUser(requireUserId(userId), orderId);
    }

    @Override
    public Page<TransactionRecord> pageTransactions(UserTransactionQueryRequest request) {
        UserTransactionQueryRequest normalized = new UserTransactionQueryRequest(
                requireUserId(request == null ? null : request.userId()),
                normalizePage(request == null ? 0 : request.pageNum()),
                normalizeSize(request == null ? 0 : request.pageSize()),
                request == null ? null : request.orderNo(),
                request == null ? null : request.transactionType(),
                request == null ? null : request.status());
        return accountPaymentQueryService.listTransactionsByUser(normalized);
    }

    /**
     * 身份必填校验：RPC 没有会话，缺 userId 一律拒绝，不做「查全量」的兜底。
     *
     * @param userId 用户标识
     * @return 用户标识
     */
    private static Long requireUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("缺少有效的 userId：RPC 查询必须显式指定用户身份");
        }
        return userId;
    }

    /**
     * 页码归一。
     *
     * @param page 页码
     * @return 不小于 1 的页码
     */
    private static int normalizePage(int page) {
        return page < 1 ? 1 : page;
    }

    /**
     * 每页条数归一。
     *
     * @param size 每页条数
     * @return 落在 1..100 的条数
     */
    private static int normalizeSize(int size) {
        if (size < 1) {
            return 10;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
