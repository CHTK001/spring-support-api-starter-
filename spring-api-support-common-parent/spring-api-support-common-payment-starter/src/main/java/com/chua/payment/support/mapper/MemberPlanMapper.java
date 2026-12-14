package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.MemberPlan;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会员套餐 Mapper
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface MemberPlanMapper extends BaseMapper<MemberPlan> {

    /**
     * 锁定有效套餐行；开通下单与修改删除必须在同一事务内使用此入口。
     *
     * @param id 套餐标识
     * @return 最新套餐，不存在或已删除时返回 null
     */
    default MemberPlan selectForUpdate(Long id) {
        return selectOne(new LambdaQueryWrapper<MemberPlan>()
                .eq(MemberPlan::getId, id)
                .and(w -> w.isNull(MemberPlan::getDeleted).or().eq(MemberPlan::getDeleted, 0))
                .last("FOR UPDATE"));
    }
}
