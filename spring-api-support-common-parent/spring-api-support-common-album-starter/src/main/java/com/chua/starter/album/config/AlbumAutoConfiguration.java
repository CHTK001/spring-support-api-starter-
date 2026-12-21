package com.chua.starter.album.config;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 通用相册模块自动配置。
 *
 * <p>经 {@code META-INF/spring/*.imports} 注册，自带组件与 Mapper 扫描：
 * 宿主依赖本 starter 即可获得相册与照片元数据能力，不需要宿主补扫描包。</p>
 *
 * <p>边界与解耦：本模块只持有相册/照片元数据与业务规则，文件本体由宿主既有
 * {@code /v2/file/upload}（filesystem 的 FileStorage）承载，本模块存
 * {@code fileKey/fileUrl} 引用；AI 标注只消费 utils 底层的 {@code ChatClient} 契约
 * 与 {@code ObjectProvider<ChatClientCatalog>}（自定义高优先级 Bean 优先、其次
 * ai-starter 聚合默认、再兜底降级），编译期不依赖 ai-starter。</p>
 *
 * @since 4.0.0.52
 */
@Slf4j
@Configuration
@ComponentScan(basePackages = "com.chua.starter.album")
@MapperScan(basePackages = "com.chua.starter.album.mapper")
public class AlbumAutoConfiguration {

    public AlbumAutoConfiguration() {
        log.info("[Album] 通用相册模块自动配置已加载");
    }
}
