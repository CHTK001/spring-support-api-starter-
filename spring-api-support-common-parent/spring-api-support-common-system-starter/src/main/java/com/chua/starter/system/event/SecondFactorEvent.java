package com.chua.starter.system.event;

/**
 * 二次认证扩展埋点，不包含挑战凭证、验证码或完整投递目标。
 * @param userId 用户 ID
 * @param tenantId 租户标识
 * @param channel 验证渠道，后续可扩展 EMAIL
 * @param phase 生命周期阶段
 * @author CH
 */
public record SecondFactorEvent(Integer userId, String tenantId, String channel, Phase phase) {
    /** 二次认证生命周期。 */
    public enum Phase {
        /** 首次身份校验通过并建立挑战。 */
        CHALLENGED,
        /** 短信渠道确认投递。 */
        CODE_SENT,
        /** 失败校验。 */
        REJECTED,
        /** 验证通过并核销挑战，尚未代表令牌签发成功。 */
        VERIFIED
    }
}
