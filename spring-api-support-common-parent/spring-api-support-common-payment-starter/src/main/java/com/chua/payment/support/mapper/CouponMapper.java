package com.chua.payment.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chua.payment.support.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 用户优惠券 Mapper
 *
 * @author CH
 * @since 4.0.0
 */
@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    /**
     * 当前读统计全部发券历史，包含软删除记录；调用方先持有模板锁。
     *
     * @param templateId 模板标识
     * @return 历史发放数量
     */
    @Select("SELECT COUNT(*) FROM pay_coupon WHERE pay_coupon_template_id = #{templateId} FOR UPDATE")
    long countIssuedForUpdate(@Param("templateId") Long templateId);
}
