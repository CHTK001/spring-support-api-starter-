package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.MemberOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会员开通订单 Mapper
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface MemberOrderMapper extends BaseMapper<MemberOrder> {

    /**
     * 锁定有效开通订单行；支付收口必须在同一事务内使用此入口。
     *
     * @param id 订单标识
     * @return 最新订单，不存在或已删除时返回 null
     */
    default MemberOrder selectForUpdate(Long id) {
        return selectOne(new LambdaQueryWrapper<MemberOrder>()
                .eq(MemberOrder::getId, id)
                .and(w -> w.isNull(MemberOrder::getDeleted).or().eq(MemberOrder::getDeleted, 0))
                .last("FOR UPDATE"));
    }
}
