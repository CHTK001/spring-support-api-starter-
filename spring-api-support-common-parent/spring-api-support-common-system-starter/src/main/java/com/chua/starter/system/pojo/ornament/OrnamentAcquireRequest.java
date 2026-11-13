package com.chua.starter.system.pojo.ornament;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 领取饰品的请求体
 *
 * <p>只对 {@code acquire=limited} 的目录项有意义；default 项人人可戴，领取是幂等空操作。</p>
 *
 * @author CH
 * @since 4.0.0
 */
@Data
@Schema(description = "饰品领取请求")
public class OrnamentAcquireRequest {

    @Schema(description = "饰品ID")
    private Integer ornamentId;
}
