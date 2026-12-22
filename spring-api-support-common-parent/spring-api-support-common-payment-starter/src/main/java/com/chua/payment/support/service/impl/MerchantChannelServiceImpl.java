package com.chua.payment.support.service.impl;

import com.chua.payment.support.channel.bridge.PaymentChannelBridge;
import com.chua.payment.support.cache.PaymentMerchantCache;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.chua.payment.support.configuration.PaymentCipherService;
import com.chua.payment.support.configuration.AlipayPlatformSettings;
import com.chua.payment.support.provider.PaymentProviderGatewayRegistry;
import com.chua.starter.tencent.support.properties.TencentWechatPayProperties;
import com.chua.payment.support.dto.ChannelConfigDTO;
import com.chua.payment.support.entity.Merchant;
import com.chua.payment.support.entity.MerchantChannel;
import com.chua.payment.support.entity.PaymentOrder;
import com.chua.payment.support.enums.ChannelStatus;
import com.chua.payment.support.enums.PaymentChannelType;
import com.chua.payment.support.exception.PaymentException;
import com.chua.payment.support.mapper.MerchantChannelMapper;
import com.chua.payment.support.mapper.MerchantMapper;
import com.chua.payment.support.mapper.PaymentOrderMapper;
import com.chua.payment.support.service.MerchantChannelService;
import com.chua.payment.support.service.PaymentCallbackUrlResolver;
import com.chua.payment.spi.result.ChannelBalance;
import com.chua.payment.support.vo.ChannelBalanceVO;
import com.chua.payment.support.vo.ChannelCredentialCheckVO;
import com.chua.payment.support.vo.MerchantChannelVO;
import com.chua.payment.support.vo.PaymentMethodGuideVO;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.chua.common.support.utils.CollectionUtils;
import com.chua.common.support.utils.ObjectUtils;

/**
 * 客户渠道服务实现，负责支付渠道的增删改查、启用、禁用及路由配置。
 *
 * @author CH
 * @since 4.0.0.50
 */
@Service
@RequiredArgsConstructor
public class MerchantChannelServiceImpl implements MerchantChannelService {

    /**
     * 渠道映射器
     */
    private final MerchantChannelMapper channelMapper;
    /**
     * 商户映射器
     */
    private final MerchantMapper merchantMapper;
    /**
     * 支付订单映射器
     */
    private final PaymentOrderMapper paymentOrderMapper;
    /**
     * JSON 序列化器
     */
    private final ObjectMapper objectMapper;
    /**
     * 支付加解密服务
     */
    private final PaymentCipherService paymentCipherService;
    @Lazy
    /**
     * 支付渠道注册表
     */
    private final PaymentChannelBridge paymentChannelBridge;
    /** 与商户展示共用提交后失效边界。 */
    private final PaymentMerchantCache merchantCache;
    /** 解析商户默认通知地址。 */
    private final PaymentCallbackUrlResolver paymentCallbackUrlResolver;
    /** 支付宝接入参数平台默认值解析器（启用校验与客户端属性回落共用）。 */
    private final AlipayPlatformSettings alipayPlatformSettings;
    /** 渠道网关注册表（凭据自检取微信网关做只读查单）。 */
    private final PaymentProviderGatewayRegistry providerGatewayRegistry;

    @Override
    @Transactional(rollbackFor = Exception.class)
    /**
     * 创建渠道
     *
     * @param dto dto
     * @return 创建渠道的结果
     */
    public MerchantChannelVO createChannel(ChannelConfigDTO dto) {
        Merchant merchant = requireMerchant(dto.merchantId());
        MerchantChannel channel = new MerchantChannel();
        BeanUtils.copyProperties(dto, channel);
        channel.setExtConfig(prepareExtConfig(dto.extConfig(), null));
        channel.setChannelName(
            StringUtils.hasText(dto.channelName()) ? dto.channelName()
                : buildDefaultChannelName(dto.channelType(), dto.channelSubType()));
        channel.setApiKey(encryptIfPresent(dto.apiKey()));
        channel.setPrivateKey(encryptIfPresent(dto.privateKey()));
        channel.setStatus(dto.status() != null ? dto.status() : ChannelStatus.DISABLED.getCode());
        channel.setSandboxMode(dto.sandboxMode() != null ? dto.sandboxMode() : 0);
        PaymentMethodGuideVO guide = findGuide(dto.channelType(), dto.channelSubType());
        /**
         * 校验已启用渠道是否受当前版本支持
         * @param channel 渠道
         */
        validateEnabledChannelSupport(channel);
        channelMapper.insert(channel);
        merchantCache.evictAfterCommit();
        return convertToVO(channel, merchant, guide, paymentCallbackUrlResolver.paymentNotifyBaseUrl());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    /**
     * 更新渠道
     *
     * @param id 标识
     * @param dto dto
     * @return 更新渠道的结果
     */
    public MerchantChannelVO updateChannel(Long id, ChannelConfigDTO dto) {
        MerchantChannel channel = requireChannel(id);
        Merchant merchant = requireMerchant(channel.getMerchantId());
        String previousExtConfig = channel.getExtConfig();
        BeanUtils.copyProperties(dto, channel, "apiKey", "privateKey");
        channel.setExtConfig(prepareExtConfig(channel.getExtConfig(), previousExtConfig));
        channel.setChannelName(
            StringUtils.hasText(channel.getChannelName()) ? channel.getChannelName()
                : buildDefaultChannelName(channel.getChannelType(), channel.getChannelSubType()));
        if (StringUtils.hasText(dto.apiKey())) {
            channel.setApiKey(encryptApiKey(dto.apiKey()));
        }
        if (StringUtils.hasText(dto.privateKey())) {
            channel.setPrivateKey(encryptApiKey(dto.privateKey()));
        }
        if (dto.status() == null && channel.getStatus() == null) {
            channel.setStatus(ChannelStatus.DISABLED.getCode());
        }
        if (dto.sandboxMode() == null && channel.getSandboxMode() == null) {
            channel.setSandboxMode(0);
        }
        PaymentMethodGuideVO guide = findGuide(channel.getChannelType(), channel.getChannelSubType());
        /**
         * 校验已启用渠道是否受当前版本支持
         * @param channel 渠道
         */
        validateEnabledChannelSupport(channel);
        channelMapper.updateById(channel);
        merchantCache.evictAfterCommit();
        return convertToVO(channel, merchant, guide, paymentCallbackUrlResolver.paymentNotifyBaseUrl());
    }

    @Override
    /**
     * 获取渠道
     * @param id 长整数
     * @return 返回值
    */
    public MerchantChannelVO getChannel(Long id) {
        return merchantCache.read("channel.detail", () -> queryChannel(id), id);
    }

    /** 从持久层加载脱敏后的渠道详情。 */
    private MerchantChannelVO queryChannel(Long id) {
        MerchantChannel channel = requireChannel(id);
        Merchant merchant = merchantMapper.selectById(channel.getMerchantId());
        return convertToVO(channel, merchant, findGuide(channel.getChannelType(), channel.getChannelSubType()),
                paymentCallbackUrlResolver.paymentNotifyBaseUrl());
    }

    @Override
    /**
     * 列表渠道
     * @param channelType 字符串
     * @param merchantId 长整数
     * @param status 整数
     * @return 返回值
    */
    public List<MerchantChannelVO> listChannels(Long merchantId, String channelType, Integer status) {
        return merchantCache.read("channel.list", () -> queryChannels(merchantId, channelType, status),
                merchantId, channelType, status);
    }

    /** 从持久层加载渠道列表。 */
    private List<MerchantChannelVO> queryChannels(Long merchantId, String channelType, Integer status) {
        LambdaQueryWrapper<MerchantChannel> wrapper = new LambdaQueryWrapper<>();
        if (merchantId != null) {
            wrapper.eq(MerchantChannel::getMerchantId, merchantId);
        }
        if (StringUtils.hasText(channelType)) {
            wrapper.eq(MerchantChannel::getChannelType, channelType.toUpperCase(Locale.ROOT));
        }
        if (status != null) {
            wrapper.eq(MerchantChannel::getStatus, status);
        }
        wrapper.orderByDesc(MerchantChannel::getCreatedAt);
        String callbackBaseUrl = paymentCallbackUrlResolver.paymentNotifyBaseUrl();
        return channelMapper.selectList(wrapper).stream()
                .map(channel -> convertToVO(
                        channel,
                        merchantMapper.selectById(channel.getMerchantId()),
                        findGuide(channel.getChannelType(), channel.getChannelSubType()),
                        callbackBaseUrl))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    /**
     * 启用渠道
     *
     * @param id 标识
     * @return 是否启用成功
     */
    public boolean enableChannel(Long id) {
        MerchantChannel channel = requireChannel(id);
        channel.setStatus(ChannelStatus.ENABLED.getCode());
        /**
         * 校验已启用渠道是否受当前版本支持
         * @param channel 渠道
         */
        validateEnabledChannelSupport(channel);
        merchantCache.evictAfterCommit();
        return channelMapper.updateById(channel) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    /**
     * 禁用渠道
     *
     * @param id 标识
     * @return 是否禁用成功
     */
    public boolean disableChannel(Long id) {
        MerchantChannel channel = requireChannel(id);
        channel.setStatus(ChannelStatus.DISABLED.getCode());
        merchantCache.evictAfterCommit();
        return channelMapper.updateById(channel) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    /**
     * 删除渠道
     *
     * @param id 标识
     * @return 删除渠道的结果
     */
    public boolean deleteChannel(Long id) {
        MerchantChannel channel = requireChannel(id);
        if (ChannelStatus.ENABLED.getCode().equals(channel.getStatus())) {
            throw new PaymentException("启用中的支付方式不允许删除，请先禁用");
        }

        Long relatedOrderCount = paymentOrderMapper.selectCount(new LambdaQueryWrapper<PaymentOrder>()
                .eq(PaymentOrder::getChannelId, id)
                .ne(PaymentOrder::getDeleted, 1));
        if (relatedOrderCount != null && relatedOrderCount > 0) {
            throw new PaymentException("该支付方式已关联订单，不允许删除");
        }
        boolean deleted = channelMapper.deleteById(id) > 0;
        merchantCache.evictAfterCommit();
        return deleted;
    }

    @Override
    /**
     * 渠道凭据自检：只做本地完备性检查 + 微信只读查单，不下单、不落库。
     * @param id 渠道标识
     * @return 自检结论
     */
    public ChannelCredentialCheckVO testChannelCredential(Long id) {
        MerchantChannel channel = requireChannel(id);
        String channelType = upper(channel.getChannelType());
        String channelSubType = channel.getChannelSubType();
        LocalDateTime now = LocalDateTime.now();
        if (!"WECHAT".equals(channelType)) {
            return probeNonWechatCredential(channel, channelType, channelSubType, now);
        }
        // 先做本地完备性检查；缺项时不打微信侧，避免用错凭据空打签名错误。
        String serial = extText(parseExtConfig(channel.getExtConfig()), "merchantSerialNumber");
        String missing = firstMissingWechatField(channel, serial);
        if (missing != null) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "PARAM_INVALID",
                    "本地配置不完整，缺少：" + missing, now);
        }
        TencentWechatPayProperties properties = new TencentWechatPayProperties();
        properties.setAppId(channel.getAppId());
        properties.setMerchantId(channel.getMerchantNo());
        properties.setPrivateKey(paymentCipherService.decrypt(channel.getPrivateKey()));
        properties.setApiV3Key(paymentCipherService.decrypt(channel.getApiKey()));
        properties.setMerchantSerialNumber(serial);
        properties.setNotifyUrl(channel.getNotifyUrl());
        String probeOrderNo = "CREDCHECK" + System.currentTimeMillis();
        try {
            var gateway = providerGatewayRegistry.tencentWechatPayGateway();
            if (gateway == null) {
                return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "UNSUPPORTED",
                        "微信网关未装配，无法自检", now);
            }
            switch (upper(channelSubType)) {
                case "MINI_PROGRAM" -> gateway.queryMiniProgramOrder(properties, probeOrderNo);
                case "APP" -> gateway.queryAppOrder(properties, probeOrderNo);
                case "NATIVE" -> gateway.queryNativeOrder(properties, probeOrderNo);
                case "H5", "MWEB", "WEB" -> gateway.queryH5Order(properties, probeOrderNo);
                default -> gateway.queryJsapiOrder(properties, probeOrderNo);
            }
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "OK",
                    "凭据校验通过（探测订单已由微信侧受理）", LocalDateTime.now());
        } catch (Exception e) {
            return classifyWechatCheckError(channel, channelType, channelSubType, probeOrderNo, e);
        }
    }

    @Override
    public ChannelBalanceVO queryChannelBalance(Long id) {
        MerchantChannel channel = requireChannel(id);
        LocalDateTime now = LocalDateTime.now();
        ChannelBalance balance;
        try {
            balance = paymentChannelBridge.queryBalance(channel);
        } catch (Exception e) {
            return new ChannelBalanceVO(channel.getId(), upper(channel.getChannelType()),
                    channel.getChannelSubType(), true, false, null, null, null, null,
                    "余额查询异常: " + e.getMessage(), now);
        }
        if (balance == null) {
            return new ChannelBalanceVO(channel.getId(), upper(channel.getChannelType()),
                    channel.getChannelSubType(), false, false, null, null, null, null,
                    "渠道未返回余额结果", now);
        }
        return new ChannelBalanceVO(channel.getId(), upper(channel.getChannelType()),
                channel.getChannelSubType(), balance.supported(), balance.success(),
                balance.currency(), balance.available(), balance.frozen(), balance.total(),
                balance.message(), now);
    }

    /**
     * 非微信渠道的凭据自检：先做本地完备性检查，再用「不存在的探测单号」查单。
     *
     * <p>查单是只读接口：上游接受签名并返回"订单不存在"即证明凭据可用；
     * 返回签名/应用/密钥类错误则判凭据无效。钱包与运营网关没有第三方凭据，直接标不支持。</p>
     *
     * @param channel        渠道台账
     * @param channelType    渠道类型（大写）
     * @param channelSubType 渠道子类型
     * @param now            开始时间
     * @return 自检结论
     */
    private ChannelCredentialCheckVO probeNonWechatCredential(MerchantChannel channel, String channelType,
                                                              String channelSubType, LocalDateTime now) {
        if ("WALLET".equals(channelType) || "COMPOSITE".equals(channelType)) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "UNSUPPORTED",
                    "钱包与运营网关不使用第三方凭据，无需自检", now);
        }
        if (!paymentChannelBridge.supports(channelType, channelSubType)) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "UNSUPPORTED",
                    "该支付方式当前版本暂未实现，无法自检凭据", now);
        }
        String missing = firstMissingThirdPartyField(channel, channelType);
        if (missing != null) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "PARAM_INVALID",
                    "本地配置不完整，缺少：" + missing, now);
        }
        String probeOrderNo = "CREDCHECK" + System.currentTimeMillis();
        try {
            com.chua.payment.spi.result.PaymentResult result = paymentChannelBridge.query(channel, probeOrderNo);
            return classifyProbe(channel, channelType, channelSubType,
                    result == null ? "" : String.valueOf(result.message()), true);
        } catch (Exception e) {
            return classifyProbe(channel, channelType, channelSubType, String.valueOf(e.getMessage()), false);
        }
    }

    /**
     * 把探针返回归类成自检结论；分类规则集中在 {@link ChannelProbeClassifier}（有单元测试）。
     *
     * @param channel        渠道台账
     * @param channelType    渠道类型（大写）
     * @param channelSubType 渠道子类型
     * @param text           探针返回或异常文案
     * @param fromResult     是否来自上游响应（true）还是抛异常（false）
     * @return 自检结论
     */
    private ChannelCredentialCheckVO classifyProbe(MerchantChannel channel, String channelType, String channelSubType,
                                                   String text, boolean fromResult) {
        String category = ChannelProbeClassifier.classify(text, fromResult);
        String message = switch (category) {
            case ChannelProbeClassifier.NETWORK_ERROR ->
                    "无法连接上游（不是凭据问题）：" + abbreviate(text, 160);
            case ChannelProbeClassifier.CREDENTIAL_INVALID ->
                    "上游拒绝签名或凭据：" + abbreviate(text, 160);
            case ChannelProbeClassifier.UNAVAILABLE ->
                    "上游系统异常（非凭据问题，无法判定凭据是否可用）：" + abbreviate(text, 160);
            case ChannelProbeClassifier.OK ->
                    "凭据校验通过（探测单已被上游受理，返回：" + abbreviate(text, 80) + "）";
            default -> "上游返回不可判定错误：" + abbreviate(text, 160);
        };
        return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, category, message,
                LocalDateTime.now());
    }

    /**
     * 非微信渠道的必填项检查（与 utils 各渠道实现的必填口径一致）。
     *
     * @param channel     渠道台账
     * @param channelType 渠道类型（大写）
     * @return 首个缺失字段中文名；齐全返回 null
     */
    private String firstMissingThirdPartyField(MerchantChannel channel, String channelType) {
        Map<String, Object> ext = parseExtConfig(channel.getExtConfig());
        return switch (channelType) {
            case "ALIPAY" -> alipayMissingField(channel, ext);
            case "EPAY" -> !StringUtils.hasText(channel.getMerchantNo()) ? "易支付商户号"
                    : !StringUtils.hasText(channel.getApiKey()) ? "易支付 API 密钥" : null;
            case "QQ" -> !StringUtils.hasText(channel.getAppId()) ? "QQ 钱包 AppId"
                    : !StringUtils.hasText(channel.getMerchantNo()) ? "QQ 钱包商户号"
                    : !StringUtils.hasText(channel.getApiKey()) ? "QQ 钱包支付密钥" : null;
            case "UNIONPAY" -> !StringUtils.hasText(channel.getMerchantNo()) ? "银联商户号"
                    : !StringUtils.hasText(channel.getApiKey()) ? "银联商户 API 密钥" : null;
            case "JDPAY" -> !StringUtils.hasText(channel.getAppId()) ? "京东支付应用 ID"
                    : !StringUtils.hasText(channel.getMerchantNo()) ? "京东支付商户号"
                    : !StringUtils.hasText(channel.getPrivateKey()) ? "RSA 私钥"
                    : !StringUtils.hasText(channel.getPublicKey()) ? "RSA 公钥"
                    : !StringUtils.hasText(channel.getApiKey()) ? "DES 密钥" : null;
            case "PAYPAL" -> !StringUtils.hasText(firstText(channel.getAppId(),
                    extText(ext, "clientId"))) ? "PayPal Client ID"
                    : !StringUtils.hasText(firstText(channel.getApiKey(), extText(ext, "secret"),
                    channel.getPrivateKey())) ? "PayPal Secret" : null;
            default -> null;
        };
    }

    /**
     * 支付宝必填检查：沙箱位且填了沙箱账号时只校验沙箱字段，否则回落生产凭据。
     *
     * @param channel 渠道
     * @param ext     扩展配置
     * @return 首个缺失字段；齐全返回 null
     */
    private String alipayMissingField(MerchantChannel channel, Map<String, Object> ext) {
        if (Integer.valueOf(1).equals(channel.getSandboxMode())) {
            boolean sandboxInUse = StringUtils.hasText(extText(ext, "sandboxAppId"))
                    || StringUtils.hasText(extText(ext, "sandboxPrivateKey"))
                    || StringUtils.hasText(extText(ext, "sandboxPublicKey"));
            if (sandboxInUse) {
                return !StringUtils.hasText(extText(ext, "sandboxAppId")) ? "支付宝沙箱应用 ID"
                        : !StringUtils.hasText(extText(ext, "sandboxPrivateKey")) ? "支付宝沙箱应用私钥"
                        : !StringUtils.hasText(extText(ext, "sandboxPublicKey")) ? "支付宝沙箱公钥" : null;
            }
        }
        return !StringUtils.hasText(channel.getAppId()) ? "支付宝应用 ID"
                : !StringUtils.hasText(channel.getPrivateKey()) ? "应用私钥"
                : !StringUtils.hasText(channel.getPublicKey()) ? "支付宝公钥" : null;
    }

    /**
     * 本地完备性检查：按微信下单所需字段顺序返回首个缺失项名，齐全返回 null。
     *
     * @param channel 渠道
     * @param serial  商户证书序列号（extConfig）
     * @return 缺失字段中文名；齐全为 null
     */
    private String firstMissingWechatField(MerchantChannel channel, String serial) {
        if (!StringUtils.hasText(channel.getAppId())) {
            return "AppId";
        }
        if (!StringUtils.hasText(channel.getMerchantNo())) {
            return "商户号";
        }
        if (!StringUtils.hasText(channel.getPrivateKey())) {
            return "商户私钥";
        }
        if (!StringUtils.hasText(channel.getApiKey())) {
            return "APIv3 密钥";
        }
        if (!StringUtils.hasText(serial)) {
            return "商户证书序列号（extConfig.merchantSerialNumber）";
        }
        return null;
    }

    /**
     * 按微信网关异常分类自检结论：订单不存在=签名链已通过；其余按报文关键字归类。
     * 结论文案不回显密钥与私钥内容。
     *
     * @param channel 渠道
     * @param channelType 渠道类型
     * @param channelSubType 渠道子类型
     * @param probeOrderNo 探测订单号
     * @param e 网关异常
     * @return 自检结论
     */
    private ChannelCredentialCheckVO classifyWechatCheckError(MerchantChannel channel, String channelType,
                                                              String channelSubType, String probeOrderNo, Exception e) {
        String detail = String.valueOf(e.getMessage() == null ? "" : e.getMessage());
        String joined = (e.getClass().getSimpleName() + " " + detail).toLowerCase(Locale.ROOT);
        if (joined.contains("order_not_exist") || joined.contains("order not exist")
                || joined.contains("不存在") || joined.contains("not found")) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "ORDER_NOT_FOUND",
                    "凭据校验通过：微信侧已验签并返回「订单不存在」（探测单号 " + probeOrderNo + "），私钥/证书序列号/APIv3 密钥匹配",
                    LocalDateTime.now());
        }
        if (joined.contains("signature") || joined.contains("sign") || joined.contains("auth")
                || joined.contains("certificate") || joined.contains("unauthorized")
                || joined.contains("permission") || joined.contains("签名") || joined.contains("证书")) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "CREDENTIAL_INVALID",
                    "凭据校验失败：微信侧拒绝签名或证书（请核对商户私钥、证书序列号与 APIv3 密钥是否同商户同套）",
                    LocalDateTime.now());
        }
        if (joined.contains("not_enough") || joined.contains("noauth") || joined.contains("appid")
                || joined.contains("mchid") || joined.contains("参数")) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "PARAM_INVALID",
                    "参数校验未通过：请核对 AppId 与商户号绑定关系及 extConfig 字段（" + abbreviate(detail, 160) + "）",
                    LocalDateTime.now());
        }
        if (joined.contains("timeout") || joined.contains("connect") || joined.contains("network")
                || joined.contains("unknownhost") || joined.contains("超时") || joined.contains("连接")) {
            return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "NETWORK_ERROR",
                    "网络不可达：未能连通微信支付网关（" + abbreviate(detail, 160) + "）", LocalDateTime.now());
        }
        return new ChannelCredentialCheckVO(channel.getId(), channelType, channelSubType, "PARAM_INVALID",
                "自检未通过（" + abbreviate(detail.isBlank() ? e.getClass().getSimpleName() : detail, 200) + "）",
                LocalDateTime.now());
    }

    /**
     * 截断长文案，避免网关异常原文刷屏。
     *
     * @param text 原文
     * @param max 最大长度
     * @return 截断后文案
     */
    private String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "…";
    }

    @Override
    /**
     * 列出平台支持的支付方式目录
     * @return 返回值
    */
    public List<PaymentMethodGuideVO> listCatalog() {
        return merchantCache.read("channel.catalog", this::buildCatalog);
    }

    /** 创建当前版本支付方式目录。 */
    private List<PaymentMethodGuideVO> buildCatalog() {
        List<PaymentMethodGuideVO> list = new ArrayList<>();
        list.add(guide(
            "WECHAT", "MINI_PROGRAM", "微信小程序支付开通", "微信支付", "https://pay.wechatpay.cn/",
            "https://pay.wechatpay.cn/static/applyment_guide/applyment_detail_miniapp.shtml", null,
                "完成微信支付商户号、AppID 绑定与小程序收款接入。",
                List.of("营业执照", "法人身份证", "结算账户", "小程序 AppID", "支付回调地址"),
                List.of("申请微信支付商户号", "在商户平台绑定小程序 AppID", "配置 APIv3 密钥和证书", "配置支付回调地址", "在系统内录入配置"),
                List.of("小程序支付要求前端具备 openId 获取链路",
                        "商户号和 AppID 必须绑定",
                        "小程序端调起接口需配套小程序 SDK，后续版本提供；当前仅支持服务端下单")));
        list.add(guide(
            "WECHAT", "JSAPI", "微信 JSAPI 支付开通", "微信支付", "https://pay.wechatpay.cn/",
            "https://pay.wechatpay.cn/doc/v3/merchant/4012791877", null,
                "适用于公众号、服务号或嵌入式微信环境支付。",
                List.of("营业执照", "法人信息", "微信公众号或服务号 AppID", "支付回调地址"),
                List.of("申请微信支付商户号", "绑定公众号或服务号 AppID", "开通 JSAPI 权限", "配置 APIv3 密钥与平台证书", "回填系统配置"),
                List.of("必须能获取用户 openId", "服务商模式需额外处理子商户授权")));
        list.add(guide(
            "WECHAT", "H5", "微信 H5 支付开通", "微信支付", "https://pay.wechatpay.cn/",
            "https://pay.wechatpay.cn/doc/v3/merchant/4012791841", null,
                "适用于手机浏览器网页支付，需要申请 H5 支付权限。",
                List.of("营业执照", "域名", "ICP备案或截图", "经营场景说明", "回调地址"),
                List.of("申请微信支付商户号", "在商户平台申请 H5 支付权限", "配置 H5 支付域名", "配置 APIv3 密钥", "录入系统配置"),
                List.of("H5 支付不是默认开通能力", "回调地址必须可公网访问")));
        list.add(guide("WECHAT", "APP", "微信 APP 支付开通", "微信支付", "https://pay.wechatpay.cn/", "https://pay.wechatpay.cn/", null,
                "适用于移动应用内支付。",
                List.of("营业执照", "法人信息", "移动应用 AppID", "应用包信息"),
                List.of("申请微信支付商户号", "绑定移动应用 AppID", "配置 APIv3 密钥和证书", "录入应用支付参数"),
                List.of("需要客户端配合发起支付")));

        list.add(guide("WECHAT", "NATIVE", "微信 Native 支付开通", "微信支付", "https://pay.wechatpay.cn/", "https://pay.wechatpay.cn/", null,
                "适用于二维码主扫场景。",
                List.of("营业执照", "法人信息", "回调地址"),
                List.of("申请商户号", "配置 Native 支付参数", "生成二维码并展示给用户扫码"),
                List.of("Native 支付适合 PC 收银台和线下场景")));

        list.add(guide(
            "ALIPAY", "WEB", "支付宝电脑网站支付开通", "支付宝开放平台", "https://open.alipay.com/",
            "https://open.alipay.com/productDocument.htm", "https://open.alipay.com/support/supportCenter.htm",
                "适用于 PC 网站收款。",
                List.of("企业支付宝账号", "网站域名", "应用公钥证书", "异步通知地址"),
                List.of("在开放平台创建应用", "申请电脑网站支付产品能力", "配置公私钥和回调地址", "系统内录入应用参数"),
                List.of("正式环境和沙箱环境网关不同")));
        list.add(guide(
            "ALIPAY", "WAP", "支付宝手机网站支付开通", "支付宝开放平台", "https://open.alipay.com/",
            "https://open.alipay.com/productDocument.htm", "https://open.alipay.com/support/supportCenter.htm",
                "适用于手机浏览器网页支付。",
                List.of("企业支付宝账号", "H5 域名", "应用公钥证书", "异步通知地址"),
                List.of("创建应用", "申请手机网站支付", "配置回调和公私钥", "系统内录入网关参数"),
                List.of("移动端网页支付和电脑网站支付是不同产品能力")));
        list.add(guide(
            "ALIPAY", "APP", "支付宝 APP 支付开通", "支付宝开放平台", "https://open.alipay.com/",
            "https://open.alipay.com/productDocument.htm", "https://open.alipay.com/support/supportCenter.htm",
                "适用于移动应用内唤起支付宝支付。",
                List.of("企业支付宝账号", "应用包信息", "应用公钥证书", "回调地址"),
                List.of("创建应用", "申请 APP 支付产品", "配置应用签名", "录入系统配置"),
                List.of("需要客户端配合完成订单参数签名")));
        list.add(guide(
            "ALIPAY", "FACE_TO_FACE", "支付宝当面付开通", "支付宝开放平台", "https://open.alipay.com/",
            "https://open.alipay.com/paymentServicer/paymentServicer.htm", "https://open.alipay.com/support/supportCenter.htm",
                "适用于扫码收款、门店柜台码与 POS 场景。",
                List.of("企业支付宝账号", "门店经营信息", "应用公钥证书", "回调地址"),
                List.of("创建应用", "申请当面付能力", "作为服务商模式完成商户签约", "录入系统配置"),
                List.of("服务商模式下运营需要商户授权")));
        list.add(guide(
            "ALIPAY", "SANDBOX", "支付宝沙箱调试", "支付宝开放平台", "https://open.alipay.com/",
            "https://open.alipay.com/support/supportCenter.htm", "https://os.alipayobjects.com/rmsportal/qzepRfDMREmzZQHMwXai.pdf",
                "用于联调阶段的支付、退款、异步通知测试。",
                List.of("沙箱应用测试账号", "沙箱网关", "沙箱密钥或证书"),
                List.of("进入沙箱环境支持中心", "打开沙箱调试", "获取测试账号与测试应用参数", "系统内开启沙箱模式"),
                List.of("联调完成后必须切回正式网关")));

        list.add(guide("WALLET", "BALANCE", "站内钱包余额", "平台内部钱包", null, null, null,
                "用于账户余额支付及退款回退余额。",
                List.of("钱包开关", "充值策略", "风控规则"),
                List.of("启用钱包", "配置余额储量和提现规则", "配置对账策略"),
                List.of("钱包能力不依赖第三方收银，但账务职责在平台自身")));
        list.add(guide("EPAY", "JSAPI", "易支付微信 JSAPI", "易支付", "https://www.ezfpy.cn/", "https://www.ezfpy.cn/", null,
                "通过易支付网关承接微信 JSAPI 场景，系统自动路由到易支付 SPI。",
                List.of("商户号", "应用 ID", "API 密钥", "支付回调地址"),
                List.of("开通易支付商户号", "配置微信渠道参数", "录入系统并联调回调"),
                List.of("前台无需再接入 SPI，后端自动处理")));
        list.add(guide("EPAY", "MINI_PROGRAM", "易支付微信小程序", "易支付", "https://www.ezfpy.cn/", "https://www.ezfpy.cn/", null,
                "适用于通过易支付渠道发起微信小程序支付。",
                List.of("商户号", "小程序 AppID", "API 密钥", "支付回调地址"),
                List.of("开通易支付商户号", "绑定小程序参数", "联调支付与回调"),
                List.of("回调默认复用支付全局配置或商户默认配置")));
        list.add(guide("EPAY", "H5", "易支付 H5", "易支付", "https://www.ezfpy.cn/", "https://www.ezfpy.cn/", null,
                "适用于浏览器和移动端 H5 唤起支付。",
                List.of("商户号", "API 密钥", "支付回调地址", "返回地址"),
                List.of("开通易支付商户号", "配置 H5 通道", "联调浏览器回跳和异步回调"),
                List.of("建议同时配置统一回跳地址")));

        list.add(guide("QQ", "NATIVE", "QQ钱包扫码支付开通", "QQ钱包", "https://pay.qq.com/", "https://pay.qq.com/", null,
                "QQ 钱包统一下单扫码收款，IJPay-QQ 实现",
                List.of("QQ钱包商户号", "应用 AppID", "支付密钥", "回调地址"),
                List.of("开通 QQ 钱包商户", "填写 AppID 与商户号", "配置支付密钥", "配置回调地址"),
                List.of("真实资金需 QQ 钱包商户凭据到位后小额验证")));
        list.add(guide("UNIONPAY", "NATIVE", "银联扫码支付开通", "银联支付", "https://www.95516.com/", "https://www.95516.com/", null,
                "银联网关统一下单收款，IJPay-UnionPay 实现",
                List.of("银联商户号", "商户API密钥", "网关地址", "回调地址"),
                List.of("开通银联商户", "填写商户号与API密钥", "配置网关与回调"),
                List.of("真实资金需银联商户凭据到位后小额验证")));
        list.add(guide("JDPAY", "WEB", "京东支付开通", "京东支付", "https://pay.jd.com/", "https://pay.jd.com/", null,
                "京东支付收银台收款，IJPay-JDPay 实现",
                List.of("京东支付应用ID", "商户号", "RSA私钥与公钥", "DES密钥", "回调地址"),
                List.of("开通京东支付商户", "填写应用与商户信息", "配置RSA与DES密钥", "配置回调地址"),
                List.of("真实资金需京东支付凭据到位后小额验证")));
        list.add(guide("PAYPAL", "WEB", "PayPal开通", "PayPal", "https://www.paypal.com/", "https://developer.paypal.com/dashboard/", null,
                "PayPal Orders API 国际收款，IJPay-PayPal 实现；沙箱先测，生产需真实 Client ID 与 Secret",
                List.of("Client ID", "Secret", "回调地址"),
                List.of("创建 PayPal 应用", "填写 Client ID 与 Secret", "按需开启沙箱位", "配置回调地址"),
                List.of("真实资金需 PayPal 生产凭据到位后小额验证")));

        return list;
    }

    @Override
    /**
     * 加密 apiKey
     * @param apiKey 字符串
     * @return 返回值
    */
    public String encryptApiKey(String apiKey) {
        return paymentCipherService.encrypt(apiKey);
    }

    @Override
    /**
     * 解密 apiKey
     * @param encryptedKey 字符串
     * @return 返回值
    */
    public String decryptApiKey(String encryptedKey) {
        return paymentCipherService.decrypt(encryptedKey);
    }

    /**
     * 获取商户，不存在时抛出异常
     * @param merchantId 商户标识
     * @return 返回值
    */
    private Merchant requireMerchant(Long merchantId) {
        if (merchantId == null) {
            throw new PaymentException("商户ID不能为空");
        }
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw new PaymentException("商户不存在");
        }
        return merchant;
    }

    /**
     * 获取渠道，不存在时抛出异常
     *
     * @param id 标识
     * @return 获取到的渠道
     */
    private MerchantChannel requireChannel(Long id) {
        MerchantChannel channel = channelMapper.selectById(id);
        if (channel == null) {
            throw new PaymentException("渠道配置不存在");
        }
        return channel;
    }

    /**
     * 有值时执行加密
     * @param value 值
     * @return 返回值
    */
    private String encryptIfPresent(String value) {
        return StringUtils.hasText(value) ? encryptApiKey(value) : null;
    }

    /**
     * 校验已启用渠道是否受当前版本支持
     *
     * @param channel 渠道
     */
    private void validateEnabledChannelSupport(MerchantChannel channel) {
        if (channel == null || !ChannelStatus.ENABLED.getCode().equals(channel.getStatus())) {
            return;
        }
        if (!paymentChannelBridge.supports(channel.getChannelType(), channel.getChannelSubType())) {
            throw new PaymentException("当前版本未提供可启用的支付渠道实现: "
                    + channel.getChannelType()
                    + (StringUtils.hasText(channel.getChannelSubType()) ? "/" + channel.getChannelSubType() : ""));
        }
        /**
         * 校验渠道必填配置
         * @param channel 渠道
         */
        validateRequiredConfig(channel);
    }

    /**
     * 校验渠道必填配置
     *
     * @param channel 渠道
     */
    private void validateRequiredConfig(MerchantChannel channel) {
        String channelType = upper(channel.getChannelType());
        String channelSubType = upper(channel.getChannelSubType());
        if ("WECHAT".equals(channelType)) {
            /**
             * 必填文本校验
             * @param channel.getAppId() 获取 AppID
             */
            requireText(channel.getAppId(), "微信 AppId 不能为空");
            /**
             * 必填文本校验
             * @param channel.getMerchantNo() 获取商户号
             */
            requireText(channel.getMerchantNo(), "微信商户号不能为空");
            /**
             * 必填文本校验
             * @param channel.getPrivateKey() 获取私钥
             */
            requireText(channel.getPrivateKey(), "微信商户私钥不能为空");
            /**
             * 必填文本校验
             * @param channel.getApiKey() 获取 APIv3 密钥
             */
            requireText(channel.getApiKey(), "微信 APIv3 Key 不能为空");
            /**
             * 必填文本校验
             * @param extText(parseExtConfig(channel.getExtConfig()) 解析扩展配置并获取证书序列号
             */
            requireText(extText(parseExtConfig(channel.getExtConfig()), "merchantSerialNumber"),
                    "微信商户证书序列号不能为空，请在 extConfig 中提供 merchantSerialNumber");
            return;
        }
        if ("ALIPAY".equals(channelType)) {
            Map<String, Object> ext = parseExtConfig(channel.getExtConfig());
            boolean sandboxConfigured = Integer.valueOf(1).equals(channel.getSandboxMode())
                    && StringUtils.hasText(extText(ext, "sandboxAppId"))
                    && StringUtils.hasText(extText(ext, "sandboxPrivateKey"))
                    && StringUtils.hasText(extText(ext, "sandboxPublicKey"));
            if (sandboxConfigured) {
                // 沙箱卖家账号独立配置：只在沙箱位生效，允许生产凭据留空。
                requireText(extText(ext, "sandboxAppId"), "支付宝沙箱应用 ID 不能为空");
                requireText(extText(ext, "sandboxPrivateKey"), "支付宝沙箱应用私钥不能为空");
                return;
            }
            AlipayPlatformSettings.PlatformDefaults defaults = alipayPlatformSettings.defaultsSnapshot();
            /**
             * 必填文本校验
             * @param channel.getAppId() 获取 AppID
             */
            requireText(firstText(channel.getAppId(), defaults.appId()), "支付宝应用ID不能为空");
            /**
             * 必填文本校验：渠道未配置时认平台默认（平台默认私钥不回传明文，只按是否已配置判定）
             * @param channel.getPrivateKey() 获取私钥
             */
            requireText(firstText(channel.getPrivateKey(), defaults.privateKeyConfigured() ? "platform" : null),
                    "支付宝私钥不能为空");
            /**
             * 必填文本校验
             * @param channel.getPublicKey() 获取公钥
             */
            requireText(firstText(channel.getPublicKey(), defaults.alipayPublicKey()), "支付宝公钥不能为空");
            return;
        }
        if ("EPAY".equals(channelType)) {
            /**
             * 必填文本校验
             * @param channel.getMerchantNo() 获取商户号
             */
            requireText(channel.getMerchantNo(), "易支付商户号不能为空");
            /**
             * 必填文本校验
             * @param channel.getApiKey() 获取 API 密钥
             */
            requireText(channel.getApiKey(), "易支付 API 密钥不能为空");
            return;
        }
        if ("QQ".equals(channelType)) {
            requireText(channel.getAppId(), "QQ钱包 AppId 不能为空");
            requireText(channel.getMerchantNo(), "QQ钱包商户号不能为空");
            requireText(channel.getApiKey(), "QQ钱包支付密钥不能为空");
            return;
        }
        if ("UNIONPAY".equals(channelType)) {
            requireText(channel.getMerchantNo(), "银联商户号不能为空");
            requireText(channel.getApiKey(), "银联商户API密钥不能为空");
            return;
        }
        if ("JDPAY".equals(channelType)) {
            requireText(channel.getAppId(), "京东支付应用ID不能为空");
            requireText(channel.getMerchantNo(), "京东支付商户号不能为空");
            requireText(channel.getPrivateKey(), "京东支付RSA私钥不能为空");
            requireText(channel.getPublicKey(), "京东支付RSA公钥不能为空");
            requireText(channel.getApiKey(), "京东支付DES密钥不能为空");
            return;
        }
        if ("PAYPAL".equals(channelType)) {
            requireText(firstText(channel.getAppId(), extText(parseExtConfig(channel.getExtConfig()), "clientId")), "PayPal Client ID 不能为空");
            requireText(firstText(channel.getApiKey(), extText(parseExtConfig(channel.getExtConfig()), "secret"), channel.getPrivateKey()), "PayPal Secret 不能为空");
            return;
        }
        if ("COMPOSITE".equals(channelType) && "AGGREGATE_ROUTE".equals(channelSubType)) {
            Long targetChannelId = resolveRouteChannelId(channel.getExtConfig());
            if (targetChannelId == null) {
                throw new PaymentException("运营配置必须在 extConfig 中提供 targetChannelId 或 defaultChannelId");
            }
            if (ObjectUtils.nullSafeEquals(channel.getId(), targetChannelId)) {
                throw new PaymentException("运营配置不能指向自己");
            }
            MerchantChannel targetChannel = channelMapper.selectById(targetChannelId);
            if (targetChannel == null) {
                throw new PaymentException("运营配置的目标渠道不存在: " + targetChannelId);
            }
            if ("COMPOSITE".equalsIgnoreCase(targetChannel.getChannelType())) {
                throw new PaymentException("运营配置不能嵌套指向 COMPOSITE 渠道");
            }
            if (!paymentChannelBridge.supports(targetChannel.getChannelType(), targetChannel.getChannelSubType())) {
                throw new PaymentException("运营配置目标渠道当前版本不可执行: "
                        + targetChannel.getChannelType()
                        + "/" + targetChannel.getChannelSubType());
            }
        }
    }

    /**
     * 规范化扩展配置文本
     *
     * @param extConfigText 扩展配置文本
     * @return 规范化后的扩展配置文本
     */
    private String normalizeExtConfig(String extConfigText) {
        return writeExtConfig(parseExtConfig(extConfigText));
    }

    /**
     * 沙箱密钥字段：与生产凭据分开存，落库前加密，读回时打码。
     */
    private static final java.util.List<String> SANDBOX_SECRET_KEYS =
            java.util.List.of("sandboxPrivateKey", "sandboxApiKey");

    /** 已配置凭据的占位文本（前端提交该值时表示保持不变）。 */
    private static final String MASKED_SECRET = "******";

    /**
     * 准备扩展配置：沙箱密钥留空/占位时保留原值，新值加密后再落库。
     *
     * @param incomingText 本次提交的扩展配置
     * @param previousText 库里原有的扩展配置（新增时为 null）
     * @return 可落库的扩展配置
     */
    private String prepareExtConfig(String incomingText, String previousText) {
        Map<String, Object> incoming = parseExtConfig(incomingText);
        Map<String, Object> previous = parseExtConfig(previousText);
        for (String key : SANDBOX_SECRET_KEYS) {
            if (!incoming.containsKey(key)) {
                // 未提交该字段：保持库里原值
                Object previousValue = previous.get(key);
                if (previousValue != null) {
                    incoming.put(key, previousValue);
                }
                continue;
            }
            Object raw = incoming.get(key);
            String text = raw == null ? "" : String.valueOf(raw).trim();
            if (MASKED_SECRET.equals(text)) {
                // 占位回传：保持原值
                Object previousValue = previous.get(key);
                if (previousValue != null) {
                    incoming.put(key, previousValue);
                } else {
                    incoming.remove(key);
                }
                continue;
            }
            if (text.isEmpty()) {
                // 显式留空：清除该沙箱密钥
                incoming.remove(key);
                continue;
            }
            incoming.put(key, encryptApiKey(text));
        }
        return writeExtConfig(incoming);
    }

    /**
     * 读取视图前隐藏沙箱密钥，避免密文回传给前端被再次加密。
     *
     * @param extConfigText 库里的扩展配置
     * @return 打码后的扩展配置
     */
    private String maskSandboxSecrets(String extConfigText) {
        Map<String, Object> ext = parseExtConfig(extConfigText);
        boolean changed = false;
        for (String key : SANDBOX_SECRET_KEYS) {
            Object value = ext.get(key);
            if (value != null && StringUtils.hasText(String.valueOf(value))) {
                ext.put(key, MASKED_SECRET);
                changed = true;
            }
        }
        return changed ? writeExtConfig(ext) : extConfigText;
    }

    /**
     * 构建默认渠道名称
     *
     * @param channelType 渠道类型
     * @param channelSubType 渠道子类型
     * @return 构建出的默认渠道名称
     */
    private String buildDefaultChannelName(String channelType, String channelSubType) {
        String typeDesc = PaymentChannelType.descriptionOf(channelType);
        if (!StringUtils.hasText(typeDesc)) {
            typeDesc = channelType;
        }
        return StringUtils.hasText(channelSubType) ? typeDesc + "-" + channelSubType : typeDesc;
    }

    /**
     * 解析开通引导地址
     *
     * @param guide 支付方式引导
     * @return 引导地址，为空时返回 null
     */
    private String defaultGuideUrl(PaymentMethodGuideVO guide) {
        if (guide == null) {
            return null;
        }
        if (StringUtils.hasText(guide.applyUrl())) {
            return guide.applyUrl();
        }
        return guide.officialUrl();
    }

    /**
     * 查找支付方式引导
     * @param channelSubType 渠道子类型
     * @param channelType 渠道类型
     * @return 返回值
    */
    private PaymentMethodGuideVO findGuide(String channelType, String channelSubType) {
        return listCatalog().stream()
                .filter(item -> item.channelType().equalsIgnoreCase(channelType))
                .filter(item -> channelSubType == null || item.channelSubType().equalsIgnoreCase(channelSubType))
                .findFirst()
                .orElseGet(() -> listCatalog().stream()
                        .filter(item -> item.channelType().equalsIgnoreCase(channelType))
                        .findFirst()
                        .orElse(null));
    }

    /**
     * 构建支付方式引导对象
     * @param channelType 渠道类型
     * @param channelSubType 渠道子类型
     * @param title 标题
     * @param officialName 官方名称
     * @param officialUrl 官网地址
     * @param applyUrl 申请地址
     * @param sandboxUrl 沙箱地址
     * @param summary 简介
     * @param requiredMaterials 所需材料
     * @param steps 开通步骤
     * @param tips 注意事项
     * @return 支付方式引导对象
     */
    private PaymentMethodGuideVO guide(String channelType,
                                       String channelSubType,
                                       String title,
                                       String officialName,
                                       String officialUrl,
                                       String applyUrl,
                                       String sandboxUrl,
                                       String summary,
                                       List<String> requiredMaterials,
                                       List<String> steps,
                                       List<String> tips) {
        // 能力标签按 utils 支付 SPI 目录实时判定：能解析到实现即「已实现」，否则「暂未实现」。
        boolean implemented = paymentChannelBridge.supports(channelType, channelSubType);
        PaymentMethodGuideVO vo = new PaymentMethodGuideVO(
                channelType,
                channelSubType,
                title,
                officialName,
                officialUrl,
                applyUrl,
                sandboxUrl,
                summary,
                requiredMaterials,
                steps,
                tips,
                implemented,
                implemented ? PaymentMethodGuideVO.SUPPORT_LABEL_IMPLEMENTED
                        : PaymentMethodGuideVO.SUPPORT_LABEL_UNIMPLEMENTED,
                PaymentMethodGuideVO.ACCEPTANCE_LABEL_UNMEASURED);
        return vo;
    }

    /**
     * 转换为视图对象
     *
     * @param channel 渠道
     * @param merchant 商户
     * @param guide 支付方式引导
     * @return 转换后的渠道视图对象
     */
    private MerchantChannelVO convertToVO(MerchantChannel channel, Merchant merchant, PaymentMethodGuideVO guide,
                                          String callbackBaseUrl) {
        return new MerchantChannelVO(
                channel.getId(),
                channel.getMerchantId(),
                merchant != null ? merchant.getMerchantName() : null,
                channel.getChannelType(),
                channel.getChannelSubType(),
                channel.getChannelName(),
                channel.getAppId(),
                channel.getMerchantNo(),
                StringUtils.hasText(channel.getApiKey()),
                StringUtils.hasText(channel.getPrivateKey()),
                StringUtils.hasText(channel.getPublicKey()),
                StringUtils.hasText(channel.getCertPath()),
                channel.getSandboxMode(),
                channel.getNotifyUrl(),
                channel.getReturnUrl(),
                channel.getStatus(),
                ChannelStatus.descriptionOf(channel.getStatus()),
                channel.getExtConfig() == null ? null : maskSandboxSecrets(channel.getExtConfig()),
                guide != null ? guide.title() : null,
                guide != null ? defaultGuideUrl(guide) : null,
                PaymentChannelType.descriptionOf(channel.getChannelType()),
                effectiveNotifyUrl(channel, merchant, callbackBaseUrl),
                firstText(channel.getReturnUrl(), merchant != null ? merchant.getDefaultReturnUrl() : null),
                channel.getCreatedAt(),
                channel.getUpdatedAt());
    }

    /** 根据渠道优先级返回实际生效的通知地址。 */
    private String effectiveNotifyUrl(MerchantChannel channel, Merchant merchant, String callbackBaseUrl) {
        if (StringUtils.hasText(channel.getNotifyUrl())) {
            return channel.getNotifyUrl();
        }
        return paymentCallbackUrlResolver.resolveConfiguredUrl(
                merchant != null ? merchant.getDefaultNotifyUrl() : null, callbackBaseUrl);
    }

    /**
     * 解析扩展配置
     *
     * @param extConfigText 扩展配置文本
     * @return 解析后的扩展配置
     */
    private Map<String, Object> parseExtConfig(String extConfigText) {
        if (!StringUtils.hasText(extConfigText)) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(extConfigText, new TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            throw new PaymentException("支付方式扩展配置格式错误", e);
        }
    }

    /**
     * 序列化扩展配置
     *
     * @param config 扩展配置
     * @return 序列化后的扩展配置文本
     */
    private String writeExtConfig(Map<String, Object> config) {
        if (CollectionUtils.isEmpty(config)) {
            // 必须写 "{}" 而不是 null：updateById 会跳过 null 字段，导致「清除后仍保留旧值」
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(config);
        } catch (Exception e) {
            throw new PaymentException("支付方式扩展配置序列化失败", e);
        }
    }

    /**
     * 返回第一个非空文本
     *
     * @param values 候选值
     * @return 第一个非空文本，全部为空时返回 null
     */
    private String firstText(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value != null) {
                String text = String.valueOf(value);
                if (StringUtils.hasText(text)) {
                    return text;
                }
            }
        }
        return null;
    }

    /**
     * 解析路由目标渠道标识
     *
     * @param extConfigText 扩展配置文本
     * @return 解析出的目标渠道标识
     */
    private Long resolveRouteChannelId(String extConfigText) {
        Map<String, Object> extConfig = parseExtConfig(extConfigText);
        return parseLong(extConfig.get("targetChannelId"), extConfig.get("defaultChannelId"));
    }

    /**
     * 解析长整型值
     *
     * @param values 候选值
     * @return 解析出的长整型值
     */
    private Long parseLong(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            if (value instanceof Number number) {
                return number.longValue();
            }
            String text = String.valueOf(value).trim();
            if (!text.isEmpty()) {
                try {
                    return Long.parseLong(text);
                } catch (NumberFormatException ignored) {
                    throw new PaymentException("渠道扩展配置中的路由 channelId 格式错误: " + text);
                }
            }
        }
        return null;
    }

    /**
     * 转大写
     *
     * @param value 值
     * @return 转大写后的值
     */
    private String upper(String value) {
        return value == null ? null : value.toUpperCase(Locale.ROOT);
    }

    /**
     * 读取扩展配置中的文本值
     *
     * @param extConfig 扩展配置
     * @param key 键
     * @return 扩展配置中的文本值
     */
    private String extText(Map<String, Object> extConfig, String key) {
        Object value = extConfig.get(key);
        return value == null ? null : String.valueOf(value);
    }

    /**
     * 校验必填文本
     *
     * @param value 值
     * @param message 错误消息
     * @return 校验通过的文本
     */
    private String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new PaymentException(message);
        }
        return value;
    }

    @Override
    /**
     * 获取商户的钱包渠道
     * @param merchantId 长整数
     * @return 返回值
    */
    public MerchantChannel getWalletChannel(Long merchantId) {
        if (merchantId == null) {
            throw new PaymentException("商户ID不能为空");
        }
        return merchantCache.read("channel.wallet", () -> queryWalletChannel(merchantId), merchantId);
    }

    /** 查询可用的钱包渠道，失败不缓存。 */
    private MerchantChannel queryWalletChannel(Long merchantId) {
        MerchantChannel channel = channelMapper.selectOne(new LambdaQueryWrapper<MerchantChannel>()
                .eq(MerchantChannel::getMerchantId, merchantId)
                .eq(MerchantChannel::getChannelType, "WALLET")
                .eq(MerchantChannel::getChannelSubType, "BALANCE")
                .eq(MerchantChannel::getStatus, 1)
                .last("limit 1"));
        if (channel == null) {
            throw new PaymentException("商户未开通钱包渠道");
        }
        return channel;
    }
}
