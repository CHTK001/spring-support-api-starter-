package com.chua.starter.account.manage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.account.manage.login.SysLoginAccount;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录账号持久化接口。
 *
 * <p>只做单表读写；账号规则（唯一性、口令摘要、登录态）在
 * {@code SysLoginAccountService} 里。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Mapper
public interface SysLoginAccountMapper extends BaseMapper<SysLoginAccount> {
}
