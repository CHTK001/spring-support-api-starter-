/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.lang.code.ReturnResult
 *  com.chua.starter.common.support.oauth.AuthService
 *  com.chua.starter.common.support.oauth.CurrentUser
 *  com.chua.starter.docker.support.DockerHostContext
 *  com.chua.starter.docker.support.DockerHostContextCodec
 *  com.chua.starter.docker.support.DockerHostContextCodec$Issued
 *  lombok.Generated
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.beans.factory.ObjectProvider
 *  org.springframework.http.HttpStatus
 *  org.springframework.http.HttpStatusCode
 *  org.springframework.web.server.ResponseStatusException
 */
package com.chua.starter.server.support.docker;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.common.support.oauth.CurrentUser;
import com.chua.starter.docker.support.DockerHostContext;
import com.chua.starter.docker.support.DockerHostContextCodec;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.model.SshCredential;
import com.chua.starter.server.support.service.ServerHostService;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.server.ResponseStatusException;

public class DockerHostContextIssuer {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(DockerHostContextIssuer.class);
    private final ServerHostService serverHostService;
    private final DockerHostContextCodec hostContextCodec;
    private final ObjectProvider<AuthService> authServiceProvider;

    public ReturnResult<Map<String, Object>> issue(Long hostId) {
        String userId = this.requireLoginUserId();
        ReturnResult<MsServerHost> hostResult = this.serverHostService.get(hostId);
        if (hostResult == null || !hostResult.isOk() || hostResult.getData() == null) {
            String msg = hostResult == null ? "主机不存在" : hostResult.getMsg();
            return ReturnResult.error((String)(msg + ": " + hostId));
        }
        MsServerHost host = (MsServerHost)((Object)hostResult.getData());
        ReturnResult<SshCredential> credentialResult = this.serverHostService.resolveCredential(hostId, null);
        if (credentialResult == null || !credentialResult.isOk()) {
            String msg = credentialResult == null ? "凭据解析失败" : credentialResult.getMsg();
            return ReturnResult.error((String)msg);
        }
        SshCredential credential = (SshCredential)credentialResult.getData();
        DockerHostContext draft = new DockerHostContext(host.getId(), host.getServerHostName(), host.getServerHostAddress(), host.getServerHostPort(), host.getServerHostOsType(), host.getServerHostDockerMode(), host.getServerHostDockerApiUrl(), credential == null ? null : credential.username(), credential == null ? null : credential.password(), credential == null ? null : credential.privateKey(), userId, 0L, "");
        DockerHostContextCodec.Issued issued = this.hostContextCodec.issue(draft);
        LinkedHashMap<String, Object> data = new LinkedHashMap<String, Object>(4);
        data.put("token", issued.token());
        data.put("expiresAt", issued.expiresAt());
        data.put("hostId", hostId);
        log.debug("[docker] 已签发主机上下文 hostId={} userId={} expiresAt={}", new Object[]{hostId, userId, issued.expiresAt()});
        return ReturnResult.ok(data);
    }

    private String requireLoginUserId() {
        String userId;
        AuthService authService = (AuthService)this.authServiceProvider.getIfAvailable();
        if (authService == null) {
            return "";
        }
        CurrentUser user = authService.getCurrentUser();
        String string = userId = user == null ? null : user.getUserId();
        if (userId == null || userId.isBlank() || "0".equals(userId)) {
            throw new ResponseStatusException((HttpStatusCode)HttpStatus.UNAUTHORIZED, "请先登录后再管理 Docker 主机");
        }
        return userId;
    }

    @Generated
    public DockerHostContextIssuer(ServerHostService serverHostService, DockerHostContextCodec hostContextCodec, ObjectProvider<AuthService> authServiceProvider) {
        this.serverHostService = serverHostService;
        this.hostContextCodec = hostContextCodec;
        this.authServiceProvider = authServiceProvider;
    }
}

