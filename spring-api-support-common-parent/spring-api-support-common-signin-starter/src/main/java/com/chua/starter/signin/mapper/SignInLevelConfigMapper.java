package com.chua.starter.signin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.signin.model.SignInLevelConfig;
import org.apache.ibatis.annotations.Mapper;

/**
 * 签到经验等级配置映射器。
 */
@Mapper
public interface SignInLevelConfigMapper extends BaseMapper<SignInLevelConfig> {
}
