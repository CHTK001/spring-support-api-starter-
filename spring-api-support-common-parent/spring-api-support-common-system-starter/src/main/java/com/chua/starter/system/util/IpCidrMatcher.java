package com.chua.starter.system.util;

import com.chua.common.support.network.net.IpCidrUtils;

/**
 * IPv4 CIDR 匹配工具（兼容壳）。
 *
 * <p>此前为自实现，现委托 utils 的 {@link IpCidrUtils}（@since 4.0.0.43），行为一致；
 * 保留本类只为不破坏既有调用方。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
public final class IpCidrMatcher {

    /**
     * 私有构造器，禁止实例化。
     */
    private IpCidrMatcher() {
    }

    /**
     * 规范化 IP 地址或 CIDR 字符串。
     *
     * @param value 待规范化的字符串
     * @return 规范化结果
     */
    public static String canonicalize(String value) {
        return IpCidrUtils.canonicalize(value);
    }

    /**
     * 规范化 IPv4 地址。
     *
     * @param value 待规范化的 IPv4 地址
     * @return 规范化结果
     */
    public static String canonicalizeIpv4(String value) {
        return IpCidrUtils.canonicalizeIpv4(value);
    }

    /**
     * 规范化 CIDR 网段。
     *
     * @param value 待规范化的 CIDR 网段
     * @return 规范化结果
     */
    public static String canonicalizeCidr(String value) {
        return IpCidrUtils.canonicalizeCidr(value);
    }

    /**
     * 判断候选 IP 是否命中 CIDR 网段。
     *
     * @param candidateIp 候选 IP
     * @param cidr CIDR 网段
     * @return true 表示命中
     */
    public static boolean matches(String candidateIp, String cidr) {
        return IpCidrUtils.matches(candidateIp, cidr);
    }

    /**
     * 判断候选 IP 是否命中条目（支持 IP 或 CIDR）。
     *
     * @param candidateIp 候选 IP
     * @param entry IP 或 CIDR 条目
     * @return true 表示命中
     */
    public static boolean matchesEntry(String candidateIp, String entry) {
        return IpCidrUtils.matchesEntry(candidateIp, entry);
    }
}
