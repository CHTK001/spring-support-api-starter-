package com.chua.starter.signin.dto;

/**
 * 今日签到状态 DTO
 *
 * <p>替代原先以 {@code Map<String, Object>} 返回的「今日是否已签到」结果，
 * 字段名与原 Map 键保持一致，前端 JSON 契约不变。</p>
 *
 * @param signed 今日是否已签到
 * @param userId 用户标识
 *
 * @since 4.0.0.42
 * @author CH
 */
public record SignInTodayDTO(
        boolean signed,
        Long userId
) {
}
