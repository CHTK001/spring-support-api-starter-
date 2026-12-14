package com.chua.starter.signin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.signin.model.SignInLevelRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 签到经验等级规则映射器。
 */
@Mapper
public interface SignInLevelRuleMapper extends BaseMapper<SignInLevelRule> {
}
