package com.chua.starter.oauth.sso.support.parser.handler;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.lang.json.Json;
import com.chua.common.support.spi.annotations.Spi;
import com.chua.common.support.utils.MapUtils;
import com.chua.common.support.utils.StringUtils;
import com.chua.starter.account.manage.service.SysAccountAppKeyService;
import com.chua.starter.account.manage.store.SysAccountAppKey;
import com.chua.starter.oauth.client.support.user.UserResult;
import com.chua.starter.oauth.client.support.user.UserResume;
import com.chua.starter.oauth.sso.support.information.OauthAuthInformation;
import com.chua.starter.oauth.sso.support.token.TokenBlacklistService;
import lombok.extern.slf4j.Slf4j;

/**
 * AppKey 认证；身份始终取密钥所属账号，不接受请求中的用户编码覆盖。
 * @author CH
 */
@Slf4j
@Spi("appkey")
public class AppKeyAuthorizationHandler implements AuthorizationHandler {

    @Override
    public ReturnResult<String> authenticate(OauthAuthInformation information, String token,
                                             String cookie, String userCode) {
        try {
            String key = credential(information, "appKey");
            if (StringUtils.isBlank(key)) {
                key = credential(information, "ak");
            }
            if (StringUtils.isBlank(key)) {
                key = userCode;
            }
            SysAccountAppKeyService service = information.getApplicationContext()
                    .getBean(SysAccountAppKeyService.class);
            SysAccountAppKey record = service.getByAppKey(key);
            if (!service.isUsable(record, information.resolveTrustedClientAddress())
                    || !verifyCredential(information, record)) {
                return ReturnResult.error("应用凭据无效或不允许访问");
            }
            String owner = record.getOwner();
            if (StringUtils.isBlank(owner)) {
                return ReturnResult.error("应用凭据未绑定账号");
            }
            TokenBlacklistService blacklist = information.getApplicationContext().getBean(TokenBlacklistService.class);
            if (blacklist.isUserBlacklisted(owner)) {
                return ReturnResult.error("用户已被禁用");
            }
            UserResult identity = new UserResult();
            identity.setUserId(owner);
            identity.setLoginType("WEB");
            UserResume resume = information.getLoginCheck().getUserInfo(identity);
            if (resume == null || StringUtils.isNotBlank(resume.getMessage()) || !owner.equals(resume.getUserId())) {
                return ReturnResult.error("密钥所属账号不可用");
            }
            // 不向返回对象写入 AppKey 或 secret。
            try {
                service.touch(key);
            } catch (Exception exception) {
                log.warn("应用认证使用统计提交失败", exception);
            }
            return ReturnResult.ok(information.encodeHex(Json.toJson(resume)));
        } catch (Exception exception) {
            log.error("应用凭据认证失败", exception);
            return ReturnResult.error("应用凭据认证失败");
        }
    }

    /**
     * 扩展模式在统一记录校验后验证其凭据。
     * @param information 请求信息
     * @param record 密钥记录
     * @return 凭据是否匹配
     */
    protected boolean verifyCredential(OauthAuthInformation information, SysAccountAppKey record) {
        return true;
    }

    /**
     * 从认证信封或请求头读取凭据，不读取查询参数。
     * @param information 请求信息
     * @param name 字段名称
     * @return 字段值
     */
    protected String credential(OauthAuthInformation information, String name) {
        String value = MapUtils.getString(information.getBodyData(), name);
        return StringUtils.isNotBlank(value) ? value : information.getRequestHeaderValue(name);
    }

    @Override
    public boolean supports(String subProtocol, String token, String userCode) {
        return StringUtils.isBlank(subProtocol) && StringUtils.isBlank(token) && StringUtils.isNotBlank(userCode);
    }
}
