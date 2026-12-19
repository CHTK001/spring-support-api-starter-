package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.entity.PaymentRpcAuditLog;
import org.apache.ibatis.annotations.Mapper;

/**
 * RPC 调用审计记录 Mapper。
 *
 * <p>对应实体 {@link PaymentRpcAuditLog} 与数据表 {@code pay_rpc_audit_log}；
 * 只做单表通用 CRUD，写入方是部署壳的鉴权网关。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Mapper
public interface PaymentRpcAuditLogMapper extends BaseMapper<PaymentRpcAuditLog> {
}
