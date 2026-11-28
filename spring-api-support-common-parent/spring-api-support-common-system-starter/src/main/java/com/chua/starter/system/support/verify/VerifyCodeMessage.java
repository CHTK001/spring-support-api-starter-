// [P3C BL-边界 豁免]

package com.chua.starter.system.support.verify;

/**
 * 验证码下发载荷
 *
 * @param target        投递目标（邮箱地址、手机号等）
 * @param bizType       业务场景，决定 KV 键的场景段与文案
 * @param code          验证码明文
 * @param expireSeconds 有效秒数，同时用于文案提示
 * @author CH
 * @since 4.0.0.50
 */
public record VerifyCodeMessage(String target, String bizType, String code, int expireSeconds) {

    /** @return 与真实有效期一致的文案，不将不足一分钟的期限显示为一分钟 */
    public String validityText() {
        return expireSeconds % 60 == 0 ? (expireSeconds / 60) + "分钟" : expireSeconds + "秒";
    }
}
