/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.lang.code.ReturnResult
 *  com.chua.starter.docker.support.DockerHostLedger
 *  lombok.Generated
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 */
package com.chua.starter.server.support.docker;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.docker.support.DockerHostLedger;
import com.chua.starter.server.support.entity.MsServerHost;
import com.chua.starter.server.support.service.ServerHostService;
import lombok.Generated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DockerHostLedgerImpl
implements DockerHostLedger {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(DockerHostLedgerImpl.class);
    private final ServerHostService serverHostService;

    public boolean existsByAddress(String address) {
        return address != null && !this.serverHostService.listByAddress(address).isEmpty();
    }

    public Long registerHost(String name, String address, int port, String osType, String dockerMode) {
        MsServerHost host = new MsServerHost();
        host.setServerHostName(name);
        host.setServerHostAddress(address);
        host.setServerHostPort(port);
        host.setServerHostOsType(osType);
        host.setServerHostDockerMode(dockerMode);
        ReturnResult<MsServerHost> created = this.serverHostService.create(host);
        if (created == null || !created.isOk() || created.getData() == null) {
            log.warn("[docker] 主机登记未成功: {}", (Object)(created == null ? "无返回" : created.getMsg()));
            return null;
        }
        return ((MsServerHost)((Object)created.getData())).getId();
    }

    @Generated
    public DockerHostLedgerImpl(ServerHostService serverHostService) {
        this.serverHostService = serverHostService;
    }
}

