package com.chua.starter.system.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.common.support.utils.CookieUtil;
import com.chua.starter.oauth.client.support.annotation.TokenForIgnore;
import com.chua.starter.oauth.sso.support.check.LoginCheck;
import com.chua.starter.oauth.sso.support.properties.ThirdPartyLoginProperties;
import com.chua.starter.service.SysSettingService;
import com.chua.starter.service.dto.setting.SysSettingThirdPartyCredential;
import com.chua.starter.system.pojo.LoginResult;
import com.chua.starter.system.pojo.WechatMiniQrCodeVO;
import com.chua.starter.system.service.SysLoginService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.zhyd.oauth.cache.AuthDefaultStateCache;
import me.zhyd.oauth.cache.AuthStateCache;
import me.zhyd.oauth.model.AuthUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 微信小程序扫码登录
 *
 * <p>补上 {@code /v2/user} 里缺失的「小程序登录」能力，与 {@code ThirdLoginController}
 * 同属一个免鉴权入口族。整体分四步：</p>
 * <ol>
 *   <li>{@code GET /qrcode}：服务端调微信 {@code wxa/getwxacodeunlimit} 出小程序码；</li>
 *   <li>{@code GET /qrcode/state}：登录页轮询扫码状态；</li>
 *   <li>{@code POST /qrcode/confirm}：用户扫码进入小程序后，小程序端带 {@code wx.login()}
 *       的 code 确认本次扫码；</li>
 *   <li>{@code POST /qrcode/exchange}：登录页用 scene 一次性换取登录结果。</li>
 * </ol>
 *
 * <p>{@code POST /login} 供小程序内部直接登录（code 换票），不经过扫码。</p>
 *
 * <p>凭据来源与三方登录配置一致：优先读 {@code sys_setting}（{@code sso} 分组下
 * {@code Wechat_mini} 开关 + {@code wechat_mini} 分组下 clientId/clientSecret），
 * 未配置时回落到 {@code plugin.oauth.third-party.login.wechat-mini.*}。</p>
 *
 * @author CH
 * @since 4.0.0.51
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/v2/user/third/wechat_mini")
@Tag(name = "微信小程序登录", description = "小程序扫码登录与小程序内 code 换票")
public class WechatMiniQrLoginController {

    /**
     * 平台标识，同时是 {@code sso} 分组下的开关名
     */
    private static final String PLATFORM = "wechat_mini";

    /**
     * 扫码场景值缓存前缀
     */
    private static final String SCENE_STATE_PREFIX = "wechat_mini_qr_state_";

    /**
     * 扫码确认后 openid 的缓存前缀
     */
    private static final String SCENE_OPENID_PREFIX = "wechat_mini_qr_openid_";

    /**
     * 小程序 session_key 缓存前缀（与 oauth 侧 {@code OAuth2LoginController} 对齐）
     */
    private static final String SESSION_KEY_PREFIX = "wechat_mini_session_";

    /**
     * 小程序 access_token 缓存键
     */
    private static final String ACCESS_TOKEN_KEY = "wechat_mini_access_token";

    /**
     * 扫码状态：等待扫码
     */
    private static final String STATE_WAITING = "WAITING";

    /**
     * 扫码状态：已确认，可换票
     */
    private static final String STATE_CONFIRMED = "CONFIRMED";

    /**
     * 扫码状态：二维码不存在或已过期
     */
    private static final String STATE_EXPIRED = "EXPIRED";

    /**
     * 二维码有效期（毫秒）
     */
    private static final long SCENE_TTL_MS = 300_000L;

    /**
     * 二维码有效期（秒）
     */
    private static final long SCENE_TTL_SECONDS = SCENE_TTL_MS / 1000L;

    /**
     * 小程序 session_key 缓存时长（毫秒），微信侧有效期 3 天
     */
    private static final long SESSION_KEY_TTL_MS = 259_200_000L;

    /**
     * call 微信接口的连接/读取超时（毫秒）
     */
    private static final int HTTP_TIMEOUT_MS = 5_000;

    /**
     * scene 随机串长度（微信上限 32 个字符）
     */
    private static final int SCENE_LENGTH = 24;

    /**
     * 小程序码默认边长（像素）
     */
    private static final int DEFAULT_QR_CODE_WIDTH = 280;

    /**
     * 小程序码默认版本
     */
    private static final String DEFAULT_ENV_VERSION = "release";

    private static final String WECHAT_ACCESS_TOKEN_URL =
            "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s";

    private static final String WECHAT_CODE2SESSION_URL =
            "https://api.weixin.qq.com/sns/jscode2session?appid=%s&secret=%s&js_code=%s&grant_type=authorization_code";

    private static final String WECHAT_QR_CODE_URL =
            "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=%s";

    /**
     * 三方登录配置（DB 未配置凭据时回落）
     */
    private final ThirdPartyLoginProperties thirdPartyLoginProperties;

    /**
     * 登录检查，负责按 openid 查绑定并签发令牌
     */
    private final LoginCheck loginCheck;

    /**
     * 系统配置服务，读取 DB 内的平台开关与凭据
     */
    private final SysSettingService sysSettingService;

    /**
     * 登录服务，用于把登录结果转成系统登录响应
     */
    private final SysLoginService sysLoginService;

    /**
     * 扫码状态缓存（与三方登录 state 共用进程内缓存）
     */
    private final AuthStateCache authStateCache = AuthDefaultStateCache.INSTANCE;

    /**
     * scene 随机源
     */
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 生成小程序码
     *
     * @return 小程序码（data URL）与本次扫码场景值
     */
    @GetMapping("/qrcode")
    @TokenForIgnore
    @Operation(summary = "获取小程序登录码", description = "服务端调用微信接口生成小程序码，返回 data URL 与场景值")
    public ReturnResult<WechatMiniQrCodeVO> qrcode() {
        Credential credential = resolveCredential();
        if (null == credential) {
            return ReturnResult.error("微信小程序登录未启用或未配置，请联系管理员在账号管理中完善小程序凭据");
        }
        try {
            String accessToken = accessToken(credential);
            String scene = randomScene();
            byte[] image = createQrCode(accessToken, scene, credential);
            authStateCache.cache(SCENE_STATE_PREFIX + scene, STATE_WAITING, SCENE_TTL_MS);
            String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(image);
            log.info("生成小程序登录码: scene={}, page={}, envVersion={}", scene, credential.page(), credential.envVersion());
            return ReturnResult.ok(new WechatMiniQrCodeVO(scene, dataUrl, credential.page(),
                    credential.envVersion(), SCENE_TTL_SECONDS));
        } catch (IllegalStateException e) {
            log.warn("生成小程序登录码失败: {}", e.getMessage());
            return ReturnResult.error(e.getMessage());
        } catch (IOException e) {
            log.warn("生成小程序登录码网络异常: {}", e.getMessage());
            return ReturnResult.error("生成小程序码失败：无法连接微信服务器");
        }
    }

    /**
     * 轮询扫码状态
     *
     * @param scene 小程序码场景值
     * @return 状态：WAITING / SCANNED / CONFIRMED / EXPIRED
     */
    @GetMapping("/qrcode/state")
    @TokenForIgnore
    @Operation(summary = "轮询扫码状态", description = "登录页按场景值轮询，CONFIRMED 时可调用换票接口")
    public ReturnResult<Map<String, String>> qrcodeState(
            @Parameter(description = "小程序码场景值", required = true) @RequestParam String scene) {
        if (StringUtils.isBlank(scene)) {
            return ReturnResult.ok(Map.of("status", STATE_EXPIRED));
        }
        String status = authStateCache.get(SCENE_STATE_PREFIX + scene);
        Map<String, String> result = new LinkedHashMap<>(2);
        result.put("scene", scene);
        result.put("status", StringUtils.isBlank(status) ? STATE_EXPIRED : status);
        return ReturnResult.ok(result);
    }

    /**
     * 小程序端确认扫码
     *
     * <p>小程序读码进入页面后调用 {@code wx.login()} 拿到 code，连同 scene 一起提交；
     * 服务端用 code 换 openid 并写入本次场景，登录页随即可以换票。</p>
     *
     * @param scene 小程序码场景值
     * @param code  小程序 {@code wx.login()} 返回的临时凭证
     * @return 确认成功返回 true
     */
    @PostMapping("/qrcode/confirm")
    @TokenForIgnore
    @Operation(summary = "小程序确认扫码", description = "小程序端用 wx.login 的 code 确认本次扫码登录")
    public ReturnResult<Boolean> qrcodeConfirm(
            @Parameter(description = "小程序码场景值", required = true) @RequestParam String scene,
            @Parameter(description = "wx.login 临时凭证", required = true) @RequestParam String code) {
        if (StringUtils.isBlank(scene) || StringUtils.isBlank(code)) {
            return ReturnResult.error("缺少扫码场景值或登录凭证");
        }
        String state = authStateCache.get(SCENE_STATE_PREFIX + scene);
        if (StringUtils.isBlank(state)) {
            return ReturnResult.error("二维码已失效，请重新扫码");
        }
        Credential credential = resolveCredential();
        if (null == credential) {
            return ReturnResult.error("微信小程序登录未启用或未配置，请联系管理员");
        }
        try {
            Map<String, String> session = code2Session(credential, code);
            String openid = session.get("openid");
            if (StringUtils.isBlank(openid)) {
                return ReturnResult.error("微信登录凭证无效，请重新扫码");
            }
            String sessionKey = session.get("session_key");
            if (StringUtils.isNotBlank(sessionKey)) {
                authStateCache.cache(SESSION_KEY_PREFIX + openid, sessionKey, SESSION_KEY_TTL_MS);
            }
            authStateCache.cache(SCENE_OPENID_PREFIX + scene, openid, SCENE_TTL_MS);
            authStateCache.cache(SCENE_STATE_PREFIX + scene, STATE_CONFIRMED, SCENE_TTL_MS);
            log.info("小程序扫码确认: scene={}, openid={}", scene, openid);
            return ReturnResult.ok(true);
        } catch (IllegalStateException e) {
            log.warn("小程序扫码确认失败: scene={}, error={}", scene, e.getMessage());
            return ReturnResult.error(e.getMessage());
        } catch (IOException e) {
            log.warn("小程序扫码确认网络异常: scene={}, error={}", scene, e.getMessage());
            return ReturnResult.error("确认失败：无法连接微信服务器");
        }
    }

    /**
     * 登录页用场景值换票
     *
     * <p>scene 一次性使用：换票成功后立即失效，重复调用返回「二维码已失效」。</p>
     *
     * @param scene   小程序码场景值
     * @param request HTTP 请求
     * @param response HTTP 响应（成功后写 {@code x-oauth-cookie}）
     * @return 登录结果
     */
    @PostMapping("/qrcode/exchange")
    @TokenForIgnore
    @Operation(summary = "小程序扫码换票", description = "扫码确认后用场景值一次性换取登录结果")
    public ReturnResult<LoginResult> qrcodeExchange(
            @Parameter(description = "小程序码场景值", required = true) @RequestParam String scene,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (StringUtils.isBlank(scene)) {
            return ReturnResult.error("缺少扫码场景值");
        }
        String state = authStateCache.get(SCENE_STATE_PREFIX + scene);
        String openid = authStateCache.get(SCENE_OPENID_PREFIX + scene);
        if (!STATE_CONFIRMED.equals(state) || StringUtils.isBlank(openid)) {
            return ReturnResult.error("扫码尚未确认或二维码已失效");
        }
        // 先核销再登录，保证 scene 只能换一次票
        authStateCache.cache(SCENE_STATE_PREFIX + scene, STATE_EXPIRED, 1_000L);
        authStateCache.cache(SCENE_OPENID_PREFIX + scene, "", 1_000L);
        return doLogin(openid, request, response);
    }

    /**
     * 小程序内直接登录（code 换票）
     *
     * @param code     小程序 {@code wx.login()} 返回的临时凭证
     * @param request  HTTP 请求
     * @param response HTTP 响应（成功后写 {@code x-oauth-cookie}）
     * @return 登录结果
     */
    @PostMapping("/login")
    @TokenForIgnore
    @Operation(summary = "小程序内登录", description = "小程序内用 wx.login 的 code 直接换取登录结果")
    public ReturnResult<LoginResult> login(
            @Parameter(description = "wx.login 临时凭证", required = true) @RequestParam String code,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (StringUtils.isBlank(code)) {
            return ReturnResult.error("缺少登录凭证");
        }
        Credential credential = resolveCredential();
        if (null == credential) {
            return ReturnResult.error("微信小程序登录未启用或未配置，请联系管理员");
        }
        try {
            Map<String, String> session = code2Session(credential, code);
            String openid = session.get("openid");
            if (StringUtils.isBlank(openid)) {
                return ReturnResult.error("微信登录凭证无效");
            }
            String sessionKey = session.get("session_key");
            if (StringUtils.isNotBlank(sessionKey)) {
                authStateCache.cache(SESSION_KEY_PREFIX + openid, sessionKey, SESSION_KEY_TTL_MS);
            }
            return doLogin(openid, request, response);
        } catch (IllegalStateException e) {
            log.warn("小程序登录失败: {}", e.getMessage());
            return ReturnResult.error(e.getMessage());
        } catch (IOException e) {
            log.warn("小程序登录网络异常: {}", e.getMessage());
            return ReturnResult.error("登录失败：无法连接微信服务器");
        }
    }

    /**
     * 用 openid 完成登录检查并转成系统登录响应。
     *
     * @param openid   小程序 openid
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @return 登录结果
     */
    private ReturnResult<LoginResult> doLogin(String openid, HttpServletRequest request, HttpServletResponse response) {
        AuthUser authUser = AuthUser.builder()
                .uuid(openid)
                .username(openid)
                .source(PLATFORM)
                .build();
        com.chua.starter.oauth.client.support.user.LoginResult oauthResult = loginCheck.check(authUser, request);
        if (null == oauthResult) {
            log.warn("小程序登录未通过绑定检查: openid={}", openid);
            return ReturnResult.error("该微信尚未绑定系统账号，请先用账号密码登录后在个人中心绑定微信小程序");
        }
        LoginResult loginResult = LoginResult.builder()
                .userInfo(sysLoginService.buildUserInfo(oauthResult.getUserResume()))
                .tokenType("Bearer")
                .refreshToken(oauthResult.getRefreshToken())
                .accessToken(oauthResult.getToken())
                .expires(null != oauthResult.getUserResume() ? oauthResult.getUserResume().getExpireTime() : null)
                .build();
        CookieUtil.set(response, "x-oauth-cookie", oauthResult.getToken(), true);
        log.info("小程序登录成功: openid={}", openid);
        return ReturnResult.ok(loginResult);
    }

    /**
     * 解析可用凭据：DB 优先，properties 回落。
     *
     * @return 可用凭据；两处都不可用时返回 null
     */
    private Credential resolveCredential() {
        ThirdPartyLoginProperties.WechatMini config = thirdPartyLoginProperties.getWechatMini();
        String page = null == config ? "" : StringUtils.trimToEmpty(config.getPage());
        String envVersion = null == config || StringUtils.isBlank(config.getEnvVersion())
                ? DEFAULT_ENV_VERSION : config.getEnvVersion();
        int width = null == config || config.getQrCodeWidth() <= 0 ? DEFAULT_QR_CODE_WIDTH : config.getQrCodeWidth();

        SysSettingThirdPartyCredential stored = sysSettingService.getThirdPartyCredential(PLATFORM);
        if (null != stored && stored.usable()) {
            return new Credential(stored.clientId(), stored.clientSecret(), page, envVersion, width);
        }
        if (null != config && config.isEnabled()
                && StringUtils.isNotBlank(config.getClientId())
                && StringUtils.isNotBlank(config.getClientSecret())) {
            return new Credential(config.getClientId(), config.getClientSecret(), page, envVersion, width);
        }
        return null;
    }

    /**
     * 取小程序 access_token（进程内缓存，提前 5 分钟过期）。
     *
     * @param credential 小程序凭据
     * @return access_token
     * @throws IOException 网络异常
     */
    private String accessToken(Credential credential) throws IOException {
        String cached = authStateCache.get(ACCESS_TOKEN_KEY);
        if (StringUtils.isNotBlank(cached)) {
            return cached;
        }
        String url = String.format(WECHAT_ACCESS_TOKEN_URL, credential.appId(), credential.appSecret());
        String body = get(url);
        Map<String, String> json = parseFlatJson(body);
        String token = json.get("access_token");
        if (StringUtils.isBlank(token)) {
            String errmsg = json.getOrDefault("errmsg", body);
            throw new IllegalStateException("获取小程序凭据失败：" + errmsg
                    + "（请检查小程序 AppID/AppSecret 是否正确、以及服务器出口 IP 是否加入白名单）");
        }
        long expiresIn = parseLong(json.get("expires_in"), 7200L);
        authStateCache.cache(ACCESS_TOKEN_KEY, token, Math.max(60L, expiresIn - 300L) * 1000L);
        return token;
    }

    /**
     * 调 {@code wxa/getwxacodeunlimit} 生成小程序码。
     *
     * @param accessToken access_token
     * @param scene       场景值
     * @param credential  小程序凭据
     * @return PNG 二进制
     * @throws IOException 网络异常
     */
    private byte[] createQrCode(String accessToken, String scene, Credential credential) throws IOException {
        String body = "{"
                + "\"scene\":" + quote(scene) + ","
                + "\"page\":" + quote(credential.page()) + ","
                + "\"check_path\":false,"
                + "\"env_version\":" + quote(credential.envVersion()) + ","
                + "\"width\":" + credential.width()
                + "}";
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(String.format(WECHAT_QR_CODE_URL, accessToken)).openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setConnectTimeout(HTTP_TIMEOUT_MS);
            connection.setReadTimeout(HTTP_TIMEOUT_MS);
            connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                throw new IllegalStateException("生成小程序码失败：微信服务器响应 HTTP " + connection.getResponseCode());
            }
            // 成功时直接返回图片字节；失败时返回 JSON，需按内容区分
            try (InputStream in = connection.getInputStream()) {
                byte[] bytes = readAll(in);
                String contentType = connection.getContentType();
                boolean jsonResponse = null != contentType && contentType.toLowerCase().contains("json");
                if (jsonResponse || looksLikeJson(bytes)) {
                    Map<String, String> json = parseFlatJson(new String(bytes, StandardCharsets.UTF_8));
                    throw new IllegalStateException("生成小程序码失败："
                            + json.getOrDefault("errmsg", "微信未返回图片"));
                }
                return bytes;
            }
        } finally {
            if (null != connection) {
                connection.disconnect();
            }
        }
    }

    /**
     * 用 code 换 openid / session_key。
     *
     * @param credential 小程序凭据
     * @param code       小程序临时凭证
     * @return openid 与 session_key（可能缺失）
     * @throws IOException 网络异常
     */
    private Map<String, String> code2Session(Credential credential, String code) throws IOException {
        String url = String.format(WECHAT_CODE2SESSION_URL, credential.appId(), credential.appSecret(), code);
        Map<String, String> json = parseFlatJson(get(url));
        if (StringUtils.isNotBlank(json.get("errcode"))) {
            throw new IllegalStateException("微信登录失败：" + json.getOrDefault("errmsg", "未知错误")
                    + "（错误码 " + json.get("errcode") + "）");
        }
        return json;
    }

    /**
     * 发起 GET 请求并按 UTF-8 读取响应。
     *
     * @param url 请求地址
     * @return 响应文本
     * @throws IOException 网络异常
     */
    private String get(String url) throws IOException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(HTTP_TIMEOUT_MS);
            connection.setReadTimeout(HTTP_TIMEOUT_MS);
            try (InputStream in = connection.getInputStream()) {
                return new String(readAll(in), StandardCharsets.UTF_8);
            }
        } finally {
            if (null != connection) {
                connection.disconnect();
            }
        }
    }

    /**
     * 读取全部字节。
     *
     * @param in 输入流
     * @return 字节数组
     * @throws IOException 读取异常
     */
    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /**
     * 粗略判断响应体是否为 JSON（图片为二进制，首字节不会是 '{'）。
     *
     * @param bytes 响应字节
     * @return 命中返回 true
     */
    private static boolean looksLikeJson(byte[] bytes) {
        if (null == bytes || bytes.length == 0 || bytes.length > 1024) {
            return false;
        }
        for (byte b : bytes) {
            if (b == '{') {
                return true;
            }
            if (b != ' ' && b != '\n' && b != '\r' && b != '\t') {
                return false;
            }
        }
        return false;
    }

    /**
     * 解析扁平 JSON（微信接口返回均为单层键值），避免为一两个字段引入额外依赖。
     *
     * @param body JSON 文本
     * @return 键值对；无法解析时返回空 Map
     */
    static Map<String, String> parseFlatJson(String body) {
        Map<String, String> result = new LinkedHashMap<>(8);
        if (StringUtils.isBlank(body)) {
            return result;
        }
        String text = body.trim();
        int index = 0;
        while ((index = text.indexOf('"', index)) >= 0) {
            int keyEnd = text.indexOf('"', index + 1);
            if (keyEnd < 0) {
                break;
            }
            String key = text.substring(index + 1, keyEnd);
            int colon = text.indexOf(':', keyEnd + 1);
            if (colon < 0) {
                break;
            }
            int valueStart = colon + 1;
            while (valueStart < text.length() && Character.isWhitespace(text.charAt(valueStart))) {
                valueStart++;
            }
            if (valueStart >= text.length()) {
                break;
            }
            if (text.charAt(valueStart) == '"') {
                int valueEnd = text.indexOf('"', valueStart + 1);
                if (valueEnd < 0) {
                    break;
                }
                result.put(key, text.substring(valueStart + 1, valueEnd));
                index = valueEnd + 1;
            } else {
                int valueEnd = valueStart;
                while (valueEnd < text.length() && text.charAt(valueEnd) != ',' && text.charAt(valueEnd) != '}') {
                    valueEnd++;
                }
                result.put(key, text.substring(valueStart, valueEnd).trim());
                index = valueEnd;
            }
        }
        return result;
    }

    /**
     * 转义 JSON 字符串字面量。
     *
     * @param value 原始值
     * @return 带引号的字面量
     */
    private static String quote(String value) {
        if (null == value) {
            return "\"\"";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /**
     * 解析 long，失败时取默认值。
     *
     * @param value        文本
     * @param defaultValue 默认值
     * @return 解析结果
     */
    private static long parseLong(String value, long defaultValue) {
        try {
            return Long.parseLong(StringUtils.trimToEmpty(value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 生成二维码场景值（微信限制 32 字符）。
     *
     * @return 24 位十六进制串
     */
    private String randomScene() {
        byte[] bytes = new byte[SCENE_LENGTH / 2];
        secureRandom.nextBytes(bytes);
        StringBuilder builder = new StringBuilder(SCENE_LENGTH);
        for (byte b : bytes) {
            builder.append(Character.forDigit((b >> 4) & 0xF, 16));
            builder.append(Character.forDigit(b & 0xF, 16));
        }
        return builder.toString();
    }

    /**
     * 小程序凭据与出码参数
     *
     * @param appId      小程序 AppID
     * @param appSecret  小程序 AppSecret
     * @param page       落地页
     * @param envVersion 小程序版本
     * @param width      码边长
     */
    private record Credential(String appId, String appSecret, String page, String envVersion, int width) {
    }
}
