package com.chua.starter.account.manage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.account.manage.login.SysLoginAccountThirdParty;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录账号第三方绑定持久化接口。
 *
 * <p>{@code provider + openId} 唯一约束由 DDL 保证，绑定/解绑规则在
 * {@code SysLoginAccountService} 里。</p>
 *
 * @author CH
 * @since 4.0.0.52
 */
@Mapper
public interface SysLoginAccountThirdPartyMapper extends BaseMapper<SysLoginAccountThirdParty> {
}
