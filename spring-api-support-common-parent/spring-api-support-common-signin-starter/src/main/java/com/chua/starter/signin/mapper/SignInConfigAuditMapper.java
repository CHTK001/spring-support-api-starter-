package com.chua.starter.signin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.signin.model.SignInConfigAudit;
import org.apache.ibatis.annotations.Mapper;

/**
 * 签到配置审计映射器。
 */
@Mapper
public interface SignInConfigAuditMapper extends BaseMapper<SignInConfigAudit> {
}
