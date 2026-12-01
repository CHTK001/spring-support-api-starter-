package com.chua.starter.account.manage.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.starter.account.manage.store.SysAccountAkSk;
import org.apache.ibatis.annotations.Mapper;

/**
 * 外部 API AK/SK 台账 Mapper。
 *
 * @author CH
 * @since 4.0.0.60
 */
@Mapper
public interface SysAccountAkSkMapper extends BaseMapper<SysAccountAkSk> {
}
