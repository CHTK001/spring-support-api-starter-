package com.chua.starter.system.event;

import org.springframework.context.ApplicationEvent;

/**
 * H2 演示库初始化完成事件
 * <p>
 * h2 profile 下 H2DataInitializer 完成建表与基础种子后发布。
 * 各业务模块监听本事件自管本模块表的演示 schema 与种子数据，
 * 避免 system 模块直写他模块表。
 * </p>
 *
 * @since 4.0.0.51
 * @author CH
 */
public class H2DemoInitEvent extends ApplicationEvent {

    /**
     * 本次启动是否重建了演示库（drop + 建表 + 种子）
     */
    private final boolean rebuild;

    /**
     * 创建 h2演示库初始化事件 实例
     *
     * @param source  源
     * @param rebuild 是否执行了完整重建
     */
    public H2DemoInitEvent(Object source, boolean rebuild) {
        super(source);
        this.rebuild = rebuild;
    }

    /**
     * 是否重建
     *
     * @return true 表示本次启动执行了 drop + 建表 + 种子的完整重建
     */
    public boolean isRebuild() {
        return rebuild;
    }
}
