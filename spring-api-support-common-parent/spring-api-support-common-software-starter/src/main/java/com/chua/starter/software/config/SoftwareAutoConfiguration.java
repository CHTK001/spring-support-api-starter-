package com.chua.starter.software.config;

import com.chua.starter.software.service.SoftwareProviderService;
import lombok.Generated;
import org.mybatis.spring.annotation.MapperScan;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan(basePackages={"com.chua.starter.software"})
@MapperScan(basePackages={"com.chua.starter.software.mapper"})
public class SoftwareAutoConfiguration {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(SoftwareAutoConfiguration.class);

    public SoftwareAutoConfiguration(SoftwareProviderService providerService) {
        log.info("\u8f6f\u4ef6\u8d44\u6e90\u6a21\u5757\u81ea\u52a8\u914d\u7f6e\u5df2\u52a0\u8f7d");
        try {
            int inserted = providerService.importBuiltinIfAbsent();
            if (inserted > 0) {
                log.info("[software] \u5185\u7f6e\u63d0\u4f9b\u5546\u6a21\u677f\u5bfc\u5165 {} \u6761", (Object)inserted);
            }
        }
        catch (Exception e) {
            log.warn("[software] \u5185\u7f6e\u63d0\u4f9b\u5546\u6a21\u677f\u5bfc\u5165\u5931\u8d25\uff0c\u53ef\u7a0d\u540e\u5728\u63d0\u4f9b\u5546\u9875\u624b\u52a8\u5bfc\u5165: {}", (Object)e.getMessage());
        }
    }
}

