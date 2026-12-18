package com.chua.starter.payment.rpc;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.UserOrderQueryRequest;
import com.chua.payment.support.dto.UserTransactionQueryRequest;
import com.chua.payment.support.entity.TransactionRecord;
import com.chua.payment.support.rpc.client.UserPaymentRpcService;
import com.chua.payment.support.vo.OrderStateLogVO;
import com.chua.payment.support.vo.OrderVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 带鉴权/限流/审计的客户端支付查询 RPC 实现（部署壳装配，{@code @Primary}）。
 *
 * <p>对外暴露的是本类：调用方不再能用自己的 {@code userId} 查别人的单——身份一律来自
 * {@code X-RPC-Token}；报文里若带了同名字段，必须与令牌身份一致，否则按越权拒绝
 * （便于发现伪造尝试，而不是静默忽略）。业务查询仍由模块内的
 * {@code userPaymentRpcServiceImpl} 执行，本类不复制任何查询规则。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@Primary
@Service
public class GuardedUserPaymentRpcServiceImpl implements UserPaymentRpcService {

    private final RpcAuthGateway gateway;
    private final UserPaymentRpcService delegate;

    /**
     * 构造受保护的门面。
     *
     * @param gateway  鉴权网关
     * @param delegate 模块内的查询实现
     */
    public GuardedUserPaymentRpcServiceImpl(RpcAuthGateway gateway,
                                            @Qualifier("userPaymentRpcServiceImpl") UserPaymentRpcService delegate) {
        this.gateway = gateway;
        this.delegate = delegate;
    }

    @Override
    public Page<OrderVO> pageOrders(UserOrderQueryRequest request) {
        RpcPrincipal principal = gateway.authenticate();
        long start = System.nanoTime();
        try {
            requireSameUser(request == null ? null : request.userId(), principal);
            UserOrderQueryRequest scoped = new UserOrderQueryRequest(principal.userId(),
                    request == null ? 0 : request.page(),
                    request == null ? 0 : request.size(),
                    request == null ? null : request.orderNo(),
                    request == null ? null : request.status());
            Page<OrderVO> page = delegate.pageOrders(scoped);
            gateway.audit("pageOrders", principal.subject(), "OK", millis(start));
            return page;
        } catch (RuntimeException error) {
            gateway.audit("pageOrders", principal.subject(), "ERROR", millis(start));
            throw error;
        }
    }

    @Override
    public OrderVO getOrder(Long userId, Long orderId) {
        RpcPrincipal principal = gateway.authenticate();
        long start = System.nanoTime();
        try {
            requireSameUser(userId, principal);
            OrderVO order = delegate.getOrder(principal.userId(), orderId);
            gateway.audit("getOrder", principal.subject(), "OK", millis(start));
            return order;
        } catch (RuntimeException error) {
            gateway.audit("getOrder", principal.subject(), "ERROR", millis(start));
            throw error;
        }
    }

    @Override
    public List<OrderStateLogVO> listOrderLogs(Long userId, Long orderId) {
        RpcPrincipal principal = gateway.authenticate();
        long start = System.nanoTime();
        try {
            requireSameUser(userId, principal);
            List<OrderStateLogVO> logs = delegate.listOrderLogs(principal.userId(), orderId);
            gateway.audit("listOrderLogs", principal.subject(), "OK", millis(start));
            return logs;
        } catch (RuntimeException error) {
            gateway.audit("listOrderLogs", principal.subject(), "ERROR", millis(start));
            throw error;
        }
    }

    @Override
    public Page<TransactionRecord> pageTransactions(UserTransactionQueryRequest request) {
        RpcPrincipal principal = gateway.authenticate();
        long start = System.nanoTime();
        try {
            requireSameUser(request == null ? null : request.userId(), principal);
            UserTransactionQueryRequest scoped = new UserTransactionQueryRequest(principal.userId(),
                    request == null ? 0 : request.pageNum(),
                    request == null ? 0 : request.pageSize(),
                    request == null ? null : request.orderNo(),
                    request == null ? null : request.transactionType(),
                    request == null ? null : request.status());
            Page<TransactionRecord> page = delegate.pageTransactions(scoped);
            gateway.audit("pageTransactions", principal.subject(), "OK", millis(start));
            return page;
        } catch (RuntimeException error) {
            gateway.audit("pageTransactions", principal.subject(), "ERROR", millis(start));
            throw error;
        }
    }

    /**
     * 报文里的 userId 只能是令牌本人（或不填）。
     *
     * @param claimed   报文声明的 userId
     * @param principal 令牌身份
     */
    private static void requireSameUser(Long claimed, RpcPrincipal principal) {
        if (claimed == null || claimed <= 0) {
            return;
        }
        if (!claimed.equals(principal.userId())) {
            throw new RpcAuthException("拒绝越权：报文 userId=" + claimed
                    + " 与令牌身份 userId=" + principal.userId() + " 不一致，身份一律以 X-RPC-Token 为准");
        }
    }

    /**
     * 耗时毫秒。
     *
     * @param startNanos 起始纳秒
     * @return 毫秒
     */
    private static long millis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }
}
