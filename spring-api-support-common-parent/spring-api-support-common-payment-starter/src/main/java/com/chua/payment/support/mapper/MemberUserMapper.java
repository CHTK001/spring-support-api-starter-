package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.MemberUser;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户会员 Mapper
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface MemberUserMapper extends BaseMapper<MemberUser> {

    /**
     * 按商户/用户/套餐锁定会员行；开通续期与过期置位共用此入口。
     *
     * @param merchantId 商户ID
     * @param userId     用户ID
     * @param planId     套餐ID
     * @return 最新会员行，不存在时返回 null
     */
    default MemberUser selectForUpdate(Long merchantId, Long userId, Long planId) {
        return selectOne(new LambdaQueryWrapper<MemberUser>()
                .eq(MemberUser::getMerchantId, merchantId)
                .eq(MemberUser::getUserId, userId)
                .eq(MemberUser::getPlanId, planId)
                .last("FOR UPDATE"));
    }
}
