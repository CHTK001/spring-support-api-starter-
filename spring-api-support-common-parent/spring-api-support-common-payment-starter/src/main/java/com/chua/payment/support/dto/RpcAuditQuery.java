package com.chua.payment.support.dto;

/**
 * RPC 调用审计分页查询参数。
 *
 * @param pageNum  页码（默认 1）
 * @param pageSize 每页条数（默认 20，上限 200）
 * @param subject  调用主体（可选）
 * @param method   方法名（可选）
 * @param outcome  结果码（可选）
 * @author CH
 * @since 4.0.0.51
 */
public record RpcAuditQuery(int pageNum, int pageSize, String subject, String method, String outcome) {

    /**
     * 紧凑构造器：补默认值并封顶。
     */
    public RpcAuditQuery {
        pageNum = pageNum < 1 ? 1 : pageNum;
        pageSize = pageSize < 1 ? 20 : Math.min(pageSize, 200);
    }
}
