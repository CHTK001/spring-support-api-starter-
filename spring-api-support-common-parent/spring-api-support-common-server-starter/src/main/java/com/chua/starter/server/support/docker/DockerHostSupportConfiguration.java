/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.starter.common.support.oauth.AuthService
 *  com.chua.starter.docker.support.DockerHostContextCodec
 *  org.springframework.beans.factory.ObjectProvider
 *  org.springframework.boot.autoconfigure.condition.ConditionalOnClass
 *  org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
 *  org.springframework.context.annotation.Bean
 *  org.springframework.context.annotation.Configuration
 */
package com.chua.starter.server.support.docker;

import com.chua.starter.common.support.oauth.AuthService;
import com.chua.starter.docker.support.DockerHostContextCodec;
import com.chua.starter.server.support.docker.DockerHostContextIssuer;
import com.chua.starter.server.support.docker.DockerHostLedgerImpl;
import com.chua.starter.server.support.docker.ServerHostDockerController;
import com.chua.starter.server.support.service.ServerHostService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods=false)
@ConditionalOnClass(name={"com.chua.starter.docker.support.DockerHostContext"})
public class DockerHostSupportConfiguration {
    @Bean
    @ConditionalOnMissingBean
    public DockerHostContextIssuer dockerHostContextIssuer(ServerHostService serverHostService, DockerHostContextCodec hostContextCodec, ObjectProvider<AuthService> authServiceProvider) {
        return new DockerHostContextIssuer(serverHostService, hostContextCodec, authServiceProvider);
    }

    @Bean
    @ConditionalOnMissingBean
    public DockerHostLedgerImpl dockerHostLedger(ServerHostService serverHostService) {
        return new DockerHostLedgerImpl(serverHostService);
    }

    @Bean
    @ConditionalOnMissingBean
    public ServerHostDockerController serverHostDockerController(DockerHostContextIssuer issuer) {
        return new ServerHostDockerController(issuer);
    }
}

