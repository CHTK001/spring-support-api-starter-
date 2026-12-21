package com.chua.starter.server.support.controller;

import com.chua.common.support.lang.code.ReturnResult;
import com.chua.common.support.network.discovery.Discovery;
import com.chua.common.support.network.discovery.ServiceDiscovery;
import com.chua.common.support.spi.ServiceProvider;
import com.chua.starter.discovery.support.service.DiscoveryService;
import com.chua.starter.server.support.model.DiscoveryInstanceVO;
import com.chua.starter.server.support.model.DiscoveryQueryVO;
import com.chua.starter.server.support.model.DiscoveryStatusVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 服务发现 —— 独立查询接口。
 *
 * <p>「服务发现」不只是 ServerFilter 的配置项，还需要独立接口对外暴露运行态：
 * 启用的发现协议、按服务标识实时查询实例列表，以及整体状态摘要。</p>
 *
 * <p>实例来源：容器内的 {@link DiscoveryService}（{@code spring-support-discovery-starter} 提供）。
 * 原先还会复用运行中服务节点上挂载的发现过滤器连接，该能力随服务节点网关下线而移除。</p>
 *
 * @author CH
 * @since 4.0.0.42
 */
@Slf4j
@Tag(name = "监控-服务发现", description = "服务发现的独立查询接口：协议枚举 / 实例查询 / 状态摘要")
@RestController
@RequestMapping("/ms/monitor/discovery")
// discovery-starter 是 optional 依赖，不会进 fat jar；而 ObjectProvider 的泛型参数在解析注入点时必须被加载，
// 缺席会让整个应用启动失败，所以按类名做条件装配，让本控制器整体不注册
@ConditionalOnClass(name = "com.chua.starter.discovery.support.service.DiscoveryService")
@RequiredArgsConstructor
public class ServerDiscoveryController {

    /**
     * 发现服务（可选，缺失时降级）
     */
    private final ObjectProvider<DiscoveryService> discoveryServiceProvider;

    /**
     * 启用的发现协议列表。
     *
     * <p>只枚举 SPI 注册的 {@link ServiceDiscovery} 实现名。</p>
     *
     * @return 协议名列表
     */
    @Operation(summary = "启用的发现协议", description = "SPI 注册的 ServiceDiscovery 实现名")
    @GetMapping("/protocols")
    public ReturnResult<List<String>> protocols() {
        Set<String> names = new LinkedHashSet<>();
        try {
            ServiceProvider.of(ServiceDiscovery.class).forDefinitionEach(definition -> {
                String name = definition.getName();
                if (name != null && !name.isBlank()) {
                    names.add(name);
                }
            });
        } catch (Exception e) {
            log.warn("[ServerDiscovery] 枚举 ServiceDiscovery SPI 失败: {}", e.getMessage());
        }
        return ReturnResult.ok(new ArrayList<>(names));
    }

    /**
     * 按发现协议 / 服务标识实时查询实例。
     *
     * @param protocol 发现协议（SPI 名，可为空表示不限）
     * @param uriSpec  服务标识（注册时使用的服务路径）
     * @return 实例列表与说明
     */
    @Operation(summary = "查询服务实例", description = "按发现协议与/或服务标识查询实时实例")
    @GetMapping("/services")
    public ReturnResult<DiscoveryQueryVO> services(@RequestParam(required = false) String protocol,
                                                   @RequestParam(required = false) String uriSpec) {
        if (uriSpec == null || uriSpec.isBlank()) {
            return ReturnResult.ok(new DiscoveryQueryVO(List.of(), "请提供服务标识(uriSpec)后再查询"));
        }
        Set<Discovery> found = new LinkedHashSet<>();
        DiscoveryService discoveryService = discoveryServiceProvider.getIfAvailable();
        if (discoveryService != null) {
            try {
                Set<Discovery> all = discoveryService.getDiscoveryAll(protocol, uriSpec.trim());
                if (all != null) {
                    found.addAll(all);
                }
            } catch (Exception e) {
                log.warn("[ServerDiscovery] DiscoveryService 查询失败: uriSpec={} - {}", uriSpec, e.getMessage());
            }
        }

        List<DiscoveryInstanceVO> instances = new ArrayList<>(found.size());
        for (Discovery d : found) {
            instances.add(toInstance(d));
        }

        String message = instances.isEmpty()
                ? "未装配 DiscoveryService，或未查询到匹配实例，请确认服务标识与发现源配置"
                : "ok";
        return ReturnResult.ok(new DiscoveryQueryVO(instances, message));
    }

    /**
     * 发现服务状态摘要。
     *
     * @return 状态
     */
    @Operation(summary = "发现服务状态", description = "可用协议数与容器内是否装配 DiscoveryService")
    @GetMapping("/status")
    public ReturnResult<DiscoveryStatusVO> status() {
        Set<String> protocols = new LinkedHashSet<>();
        try {
            ServiceProvider.of(ServiceDiscovery.class).forDefinitionEach(d -> {
                if (d.getName() != null && !d.getName().isBlank()) {
                    protocols.add(d.getName());
                }
            });
        } catch (Exception ignored) {
            // 枚举失败不影响状态摘要
        }
        boolean present = discoveryServiceProvider.getIfAvailable() != null;
        return ReturnResult.ok(new DiscoveryStatusVO(0, new ArrayList<>(protocols), present, present));
    }

    /**
     * {@link Discovery} → 前端实例视图。
     *
     * @param d 发现信息
     * @return 实例视图
     */
    private DiscoveryInstanceVO toInstance(Discovery d) {
        return new DiscoveryInstanceVO(d.getId(), d.getHost(), d.getPort(), d.getProtocol(),
                d.getWeight(), d.getEnv(), d.getUriSpec(), d.getMetadata());
    }
}
