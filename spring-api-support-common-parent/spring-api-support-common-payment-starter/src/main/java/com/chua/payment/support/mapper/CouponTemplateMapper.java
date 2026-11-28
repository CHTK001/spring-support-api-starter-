package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.entity.CouponTemplate;
import org.apache.ibatis.annotations.Mapper;

/**
 * 优惠券模板 Mapper
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface CouponTemplateMapper extends BaseMapper<CouponTemplate> {

    /**
     * 锁定有效模板行；发放、修改和删除必须在同一事务内使用此入口。
     *
     * @param id 模板标识
     * @return 最新模板，不存在或已删除时返回 null
     */
    default CouponTemplate selectForUpdate(Long id) {
        return selectOne(new LambdaQueryWrapper<CouponTemplate>()
                .eq(CouponTemplate::getId, id)
                .and(w -> w.isNull(CouponTemplate::getDeleted).or().eq(CouponTemplate::getDeleted, 0))
                .last("FOR UPDATE"));
    }
}
