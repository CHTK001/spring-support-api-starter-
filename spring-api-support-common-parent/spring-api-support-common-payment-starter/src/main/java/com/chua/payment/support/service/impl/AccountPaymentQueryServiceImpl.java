package com.chua.payment.support.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.UserOrderQueryRequest;
import com.chua.payment.support.dto.UserTransactionQueryRequest;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.OrderItem;
import com.chua.payment.support.entity.OrderStateLog;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.entity.TransactionRecord;
import com.chua.payment.support.enums.OrderState;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.OrderItemMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.mapper.TransactionRecordMapper;
import com.chua.payment.support.service.AccountPaymentQueryService;
import com.chua.payment.support.service.OrderStateLogService;
import com.chua.payment.support.support.ChannelPayloadMasker;
import com.chua.payment.support.vo.OrderChannelPayloadVO;
import com.chua.payment.support.vo.OrderItemVO;
import com.chua.payment.support.vo.OrderStateLogVO;
import com.chua.payment.support.vo.OrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
/**
   * 账户支付查询服务实现，提供以用户为维度的订单、交易流水、状态日志查询。
   *
   * @author CH
   * @since 4.0.0.50
   */

@Service
@RequiredArgsConstructor
public class AccountPaymentQueryServiceImpl implements AccountPaymentQueryService {

      /**
       * 支付订单映射器
       */
    private final PaymentOrderMapper paymentOrderMapper;
      /**
       * 交易流水映射器
       */
    private final TransactionRecordMapper transactionRecordMapper;
      /**
       * 订单状态日志服务
       */
    private final OrderStateLogService orderStateLogService;
      /**
       * 商户映射器
       */
    private final MerchantMapper merchantMapper;
      /**
       * 商户渠道映射器
       */
    private final MerchantChannelMapper merchantChannelMapper;
      /**
        * 订单商品明细映射器
        */
    private final OrderItemMapper orderItemMapper;
    /** 支付通道桥接：按 utils 支付 SPI 目录判定订单支付方式是否已实现。 */
    private final com.chua.payment.support.channel.bridge.PaymentChannelBridge paymentChannelBridge;

    @Override
    public Page<OrderVO> listOrdersByUser(UserOrderQueryRequest request) {
        if (request == null) {
            throw new PaymentException("查询参数不能为空");
        }
        Page<PaymentOrder> source = paymentOrderMapper.selectPage(new Page<>(request.page(), request.size()), baseOrderWrapper(request
            .userId(), request.orderNo(), request.status()));
        Page<OrderVO> result = new Page<>(request.page(), request.size(), source.getTotal());
        result.setRecords(source.getRecords().stream().map(this::toOrderVO).toList());
        return result;
    }

    @Override
      /**
       * 按用户查询订单详情
       * @param id 长整数
       * @param userId 长整数
       * @return 返回值
      */
    public OrderVO getOrderByUser(Long userId, Long id) {
        return toOrderVO(requireUserOrder(userId, id));
    }

    @Override
      /**
       * 按用户查询订单状态日志列表
       * @param id 长整数
       * @param userId 长整数
       * @return 返回值
      */
    public List<OrderStateLogVO> listOrderLogsByUser(Long userId, Long id) {
          /**
           * 先校验订单归属，避免越权查询
           * @param userId 用户标识
           * @param id 标识
           */
        requireUserOrder(userId, id);
        return orderStateLogService.listByOrderId(id).stream().map(this::toLogVO).toList();
    }

    @Override
    public Page<TransactionRecord> listTransactionsByUser(UserTransactionQueryRequest request) {
        if (request == null) {
            throw new PaymentException("查询参数不能为空");
        }
        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();
        // 列名走实体映射（pay_transaction_record_order_id），不要手写裸列名 order_id：
        // 此前手写的 order_id 在线上直接 Unknown column（HTTP /account/transactions 与 RPC 同一条路径）。
        // 子查询里的 userId 是 Long，作为字面量拼接安全；子查询本身是固定文本。
        wrapper.inSql(TransactionRecord::getOrderId,
            "SELECT pay_order_id FROM pay_order WHERE pay_order_user_id = " + request.userId()
                + " AND (pay_order_deleted IS NULL OR pay_order_deleted = 0)");
        if (StringUtils.hasText(request.orderNo())) {
            wrapper.eq(TransactionRecord::getOrderNo, request.orderNo().trim());
        }
        if (StringUtils.hasText(request.transactionType())) {
            wrapper.eq(TransactionRecord::getTransactionType, request.transactionType().trim());
        }
        if (request.status() != null) {
            wrapper.eq(TransactionRecord::getStatus, request.status());
        }
        wrapper.orderByDesc(TransactionRecord::getCreatedAt);
        return transactionRecordMapper.selectPage(new Page<>(request.pageNum(), request.pageSize()), wrapper);
    }

      /**
       * 基础订单查询条件封装
       *
       * @param userId 用户标识
       * @param orderNo 订单号
       * @param status 状态
       * @return 封装后的基础订单查询条件
       */
    private LambdaQueryWrapper<PaymentOrder> baseOrderWrapper(Long userId, String orderNo, String status) {
        LambdaQueryWrapper<PaymentOrder> wrapper = new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getUserId, userId)
                .and(item -> item.isNull(PaymentOrder::getDeleted).or().eq(PaymentOrder::getDeleted, 0))
                .orderByDesc(PaymentOrder::getCreatedAt);
        if (StringUtils.hasText(orderNo)) {
            wrapper.and(item -> item.eq(PaymentOrder::getOrderNo, orderNo.trim()).or().eq(PaymentOrder::getBusinessOrderNo, orderNo.trim()));
        }
        if (StringUtils.hasText(status)) {
            wrapper.eq(PaymentOrder::getStatus, status.trim());
        }
        return wrapper;
    }

      /**
       * 获取用户订单，不存在时抛出异常
       *
       * @param userId 用户标识
       * @param id 标识
       * @return 获取到的用户订单
       */
    private PaymentOrder requireUserOrder(Long userId, Long id) {
        PaymentOrder order = paymentOrderMapper.selectOne(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getId, id)
                .eq(PaymentOrder::getUserId, userId)
                .and(item -> item.isNull(PaymentOrder::getDeleted).or().eq(PaymentOrder::getDeleted, 0))
                .last("limit 1"));
        if (order == null) {
            throw new PaymentException("订单不存在或无权访问");
        }
        return order;
    }

      /**
       * 转换为订单视图对象
       *
       * @param order 订单
       * @return 转换后的订单视图对象
       */
    private OrderVO toOrderVO(PaymentOrder order) {
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        MerchantChannel channel = order.getChannelId() != null ? merchantChannelMapper.selectById(order.getChannelId()) : null;
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, order.getId())
                .orderByAsc(OrderItem::getId));
        return new OrderVO(
                order.getId(),
                order.getOrderNo(),
                order.getBusinessOrderNo(),
                order.getMerchantId(),
                merchant != null ? merchant.getMerchantName() : null,
                order.getChannelId(),
                channel != null ? channel.getChannelName() : null,
                order.getUserId(),
                order.getChannelType(),
                order.getChannelSubType(),
                order.getOrderAmount(),
                order.getPaidAmount(),
                order.getRefundAmount(),
                order.getDiscountAmount(),
                order.getCurrency(),
                order.getStatus(),
                OrderState.descriptionOf(order.getStatus()),
                order.getSubject(),
                order.getBody(),
                order.getNotifyUrl(),
                order.getReturnUrl(),
                order.getExpireTime(),
                order.getPayTime(),
                order.getCompleteTime(),
                order.getRefundTime(),
                order.getThirdPartyOrderNo(),
                order.getRemark(),
                order.getDeleted(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                items.stream().map(this::toItemVO).toList(),
                buildChannelPayload(order),
                supportsChannel(order.getChannelType(), order.getChannelSubType()),
                supportsChannel(order.getChannelType(), order.getChannelSubType())
                        ? OrderVO.SUPPORT_LABEL_IMPLEMENTED : OrderVO.SUPPORT_LABEL_UNIMPLEMENTED);
    }

    /** 该订单支付方式当前版本是否已实现（SPI 缺失时按未实现处理，不抛异常打断查询）。 */
    private boolean supportsChannel(String channelType, String channelSubType) {
        if (channelType == null || channelType.isBlank()) {
            return false;
        }
        try {
            return paymentChannelBridge.supports(channelType, channelSubType);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /**
     * 取订单最近一笔流水的请求/响应报文组装渠道报文（密钥在 {@link ChannelPayloadMasker} 单点脱敏）。
     *
     * @param order 订单
     * @return 渠道报文；无流水时仅交易号与渠道类型
     */
    private OrderChannelPayloadVO buildChannelPayload(PaymentOrder order) {
        TransactionRecord latest = null;
        if (order.getOrderNo() != null) {
            List<TransactionRecord> rows = transactionRecordMapper.selectList(new LambdaQueryWrapper<TransactionRecord>()
                    .eq(TransactionRecord::getOrderNo, order.getOrderNo())
                    .orderByDesc(TransactionRecord::getCreatedAt)
                    .last("LIMIT 1"));
            if (rows != null && !rows.isEmpty()) {
                latest = rows.get(0);
            }
        }
        return new OrderChannelPayloadVO(
                order.getThirdPartyOrderNo(),
                order.getChannelType(),
                order.getChannelSubType(),
                latest == null ? "" : ChannelPayloadMasker.mask(latest.getRequestPayload()),
                latest == null ? "" : ChannelPayloadMasker.mask(latest.getResponsePayload()),
                latest == null ? null : latest.getTransactionNo(),
                latest == null ? null : latest.getTransactionType());
    }

      /**
        * 订单明细实体转视图对象
        *
        * @param item 明细实体
        * @return 明细视图对象
        */
    private OrderItemVO toItemVO(OrderItem item) {
        return new OrderItemVO(
                item.getId(),
                item.getProductId(),
                item.getProductName(),
                item.getUnitPrice(),
                item.getQuantity(),
                null, // 计量单位取自商品扩展表，product 域恢复后按 productId 批量补，缺失前端回落「件」
                item.getLineAmount(),
                item.getDiscountAmount(),
                item.getSource(),
                item.getCreatedAt());
    }

      /**
       * 转换为状态日志视图对象
       *
       * @param log 日志
       * @return 转换后的状态日志视图对象
       */
    private OrderStateLogVO toLogVO(OrderStateLog log) {
        return new OrderStateLogVO(
                log.getId(),
                log.getOrderId(),
                log.getFromState(),
                log.getToState(),
                log.getEvent(),
                log.getOperator(),
                log.getRemark(),
                log.getCreatedAt());
    }
}
