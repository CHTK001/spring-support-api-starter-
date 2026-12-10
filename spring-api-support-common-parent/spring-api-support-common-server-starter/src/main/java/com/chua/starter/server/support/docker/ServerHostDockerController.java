/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.chua.common.support.lang.code.ReturnResult
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  lombok.Generated
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.ResponseBody
 */
package com.chua.starter.server.support.docker;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.starter.server.support.docker.DockerHostContextIssuer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import lombok.Generated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Tag(name="服务器资产-主机", description="Docker 主机上下文签发")
@RequestMapping(value={"/ms/server/host"})
@ResponseBody
public class ServerHostDockerController {
    private final DockerHostContextIssuer dockerHostContextIssuer;

    @Operation(summary="签发 Docker 主机上下文令牌")
    @PostMapping(value={"/{id}/docker-context"})
    public ReturnResult<Map<String, Object>> dockerContext(@PathVariable Long id) {
        return this.dockerHostContextIssuer.issue(id);
    }

    @Generated
    public ServerHostDockerController(DockerHostContextIssuer dockerHostContextIssuer) {
        this.dockerHostContextIssuer = dockerHostContextIssuer;
    }
}

