package com.chua.starter.system.pojo.ornament;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 领取饰品的请求体
 *
 * <p>只对 {@code acquire=limited} 的目录项有意义；default 项人人可戴，领取是幂等空操作。</p>
 *
 * @param ornamentId 饰品ID
 * @author CH
 * @since 4.0.0
 */
@Schema(description = "饰品领取请求")
public record OrnamentAcquireRequest(

        @Schema(description = "饰品ID")
        Integer ornamentId) {
}
