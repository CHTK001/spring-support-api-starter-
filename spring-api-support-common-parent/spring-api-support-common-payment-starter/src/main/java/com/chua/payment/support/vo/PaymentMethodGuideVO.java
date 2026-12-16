package com.chua.payment.support.vo;

import java.io.Serializable;
import java.util.List;

/**
 * 支付方式开通指南
 *
 * @param channelType       渠道类型
 * @param channelSubType    渠道SUB类型
 * @param title             标题
 * @param officialName      官方名称
 * @param officialUrl       官方链接
 * @param applyUrl          申请链接
 * @param sandboxUrl        沙箱链接
 * @param summary           简介
 * @param requiredMaterials 必填材料
 * @param steps             开通步骤
 * @param tips              小贴士
 * @param implemented       当前版本是否已实现该渠道的协议调用（按 utils 支付 SPI 目录实时判定）
 * @param supportLabel      能力标签：已实现 / 未实现（给用户看支持情况）
 * @param acceptanceLabel   资金验收标签：未实测 / 已实测（真实资金闭环是否验过）
 * @author CH
 * @since 4.0.0
 */
public record PaymentMethodGuideVO(
        String channelType,
        String channelSubType,
        String title,
        String officialName,
        String officialUrl,
        String applyUrl,
        String sandboxUrl,
        String summary,
        List<String> requiredMaterials,
        List<String> steps,
        List<String> tips,
        boolean implemented,
        String supportLabel,
        String acceptanceLabel) implements Serializable {

    /** 能力标签：已实现。 */
    public static final String SUPPORT_LABEL_IMPLEMENTED = "已实现";
    /** 能力标签：未实现。 */
    public static final String SUPPORT_LABEL_UNIMPLEMENTED = "暂未实现";
    /** 资金验收标签：未实测（当前没有任何渠道完成真实资金闭环）。 */
    public static final String ACCEPTANCE_LABEL_UNMEASURED = "资金未实测";

    /** 兼容构造：默认按「未实现 + 资金未实测」标注，由目录构建时按 SPI 覆盖。 */
    public PaymentMethodGuideVO(String channelType, String channelSubType, String title, String officialName,
                                String officialUrl, String applyUrl, String sandboxUrl, String summary,
                                List<String> requiredMaterials, List<String> steps, List<String> tips) {
        this(channelType, channelSubType, title, officialName, officialUrl, applyUrl, sandboxUrl, summary,
                requiredMaterials, steps, tips, false, SUPPORT_LABEL_UNIMPLEMENTED, ACCEPTANCE_LABEL_UNMEASURED);
    }

    private static final long serialVersionUID = 1L; // 序列化版本uid
}
