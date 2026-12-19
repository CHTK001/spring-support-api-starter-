package com.chua.payment.support.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chua.payment.support.dto.RpcAuditQuery;
import com.chua.payment.support.entity.PaymentRpcAuditLog;
import com.chua.payment.support.mapper.PaymentRpcAuditLogMapper;
import com.chua.starter.common.support.annotations.Permission;
import com.chua.starter.common.support.api.permission.PermissionRules;
import com.chua.starter.common.support.lang.ReturnPageResult;
import com.chua.starter.mybatis.utils.PageResultUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * RPC 调用审计查询（管理端只读）。
 *
 * <p>数据由部署壳的鉴权网关异步写入 {@code pay_rpc_audit_log}；本控制器只读分页，
 * 不提供写入与删除接口（审计记录不允许经 API 篡改）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@RestController
@RequestMapping("/rpc/audit")
@Permission(role = {PermissionRules.ADMIN, PermissionRules.SUPER_ADMIN})
public class RpcAuditController {

    private final PaymentRpcAuditLogMapper auditLogMapper;

    /**
     * 构造审计查询控制器。
     *
     * @param auditLogMapper 审计记录映射
     */
    public RpcAuditController(PaymentRpcAuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    /**
     * 分页查询 RPC 调用审计（按时间倒序）。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    @GetMapping("/page")
    public ReturnPageResult<PaymentRpcAuditLog> page(@ModelAttribute RpcAuditQuery query) {
        LambdaQueryWrapper<PaymentRpcAuditLog> wrapper = new LambdaQueryWrapper<PaymentRpcAuditLog>()
                .orderByDesc(PaymentRpcAuditLog::getCreatedAt)
                .orderByDesc(PaymentRpcAuditLog::getId);
        if (StringUtils.hasText(query.subject())) {
            wrapper.eq(PaymentRpcAuditLog::getSubject, query.subject().trim());
        }
        if (StringUtils.hasText(query.method())) {
            wrapper.eq(PaymentRpcAuditLog::getMethod, query.method().trim());
        }
        if (StringUtils.hasText(query.outcome())) {
            wrapper.eq(PaymentRpcAuditLog::getOutcome, query.outcome().trim());
        }
        Page<PaymentRpcAuditLog> page = auditLogMapper.selectPage(
                new Page<>(query.pageNum(), query.pageSize()), wrapper);
        return PageResultUtils.ok(page);
    }
}
