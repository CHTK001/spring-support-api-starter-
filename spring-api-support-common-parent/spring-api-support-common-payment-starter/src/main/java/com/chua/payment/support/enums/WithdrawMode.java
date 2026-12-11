package com.chua.payment.support.enums;

/**
 * 提现模式。
 *
 * <p>{@link #CUSTOM} 仅允许用户自定义金额；{@link #FULL} 仅允许一次性提取全部可提现余额；
 * {@link #BOTH} 两者都可（默认，缺省按自定义金额，界面可提供「全部提现」快捷）。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public enum WithdrawMode {

    /**
     * 仅自定义额度提现
     */
    CUSTOM("自定义额度"),

    /**
     * 仅全额提现
     */
    FULL("全额提现"),

    /**
     * 两者都可
     */
    BOTH("自定义或全额");

    /**
     * 描述
     */
    private final String description;

    WithdrawMode(String description) {
        this.description = description;
    }

    /**
     * 描述
     *
     * @return 描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 解析提现模式，缺省或无法识别一律回落到 {@link #BOTH}。
     *
     * @param code 模式编码
     * @return 提现模式
     */
    public static WithdrawMode parse(String code) {
        if (code == null || code.isBlank()) {
            return BOTH;
        }
        for (WithdrawMode value : values()) {
            if (value.name().equalsIgnoreCase(code.trim())) {
                return value;
            }
        }
        return BOTH;
    }

    /**
     * 是否为合法模式编码。
     *
     * @param code 模式编码
     * @return 合法返回 true
     */
    public static boolean isValid(String code) {
        if (code == null) {
            return false;
        }
        for (WithdrawMode value : values()) {
            if (value.name().equalsIgnoreCase(code.trim())) {
                return true;
            }
        }
        return false;
    }
}
