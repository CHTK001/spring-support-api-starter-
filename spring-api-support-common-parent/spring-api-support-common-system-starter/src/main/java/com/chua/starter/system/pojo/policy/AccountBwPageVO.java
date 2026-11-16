package com.chua.starter.system.pojo.policy;

import com.chua.starter.entity.system.SysAccountBlackwhite;

import java.util.List;

/**
 * 账号黑白名单分页结果
 *
 * <p>替代原先 {@code Map<String, Object>} 手工拼装的分页结构，字段与顺序沿用原
 * {@code put}：list / total / pageNo / pageSize / pages，与前端
 * {@code AccountBlackwhitePage} 一致。</p>
 *
 * @param list     当前页记录
 * @param total    总记录数
 * @param pageNo   当前页码
 * @param pageSize 每页条数
 * @param pages    总页数
 *
 * @since 4.0.0
 * @author CH
 */
public record AccountBwPageVO(
        List<SysAccountBlackwhite> list,
        long total,
        long pageNo,
        long pageSize,
        long pages
) {
}
