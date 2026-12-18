# 自定义注解说明

> 本文件由 `ops/gen-annotation-docs.ps1` 生成，列出本模块 `src/main/java` 下声明的自定义注解。
> 语义、默认值与约束以源码 javadoc 为准；修改注解后请重新生成。

| 注解 | 包 | Target | Retention | 说明 | 源码 |
| --- | --- | --- | --- | --- | --- |
| @Debounce | com.chua.starter.system.support.debounce | @Target(ElementType.METHOD) | @Retention(RetentionPolicy.RUNTIME) | 接口防抖注解 | src/main/java/com/chua/starter/system/support/debounce/Debounce.java |
| @Menu | com.chua.starter.system.annotations | @Target({ElementType.TYPE, ElementType.METHOD}) | @Retention(RetentionPolicy.RUNTIME) | 声明式菜单注解 | src/main/java/com/chua/starter/system/annotations/Menu.java |
| @PrivilegedVisibility | com.chua.starter.system.annotations | @Target({ElementType.METHOD, ElementType.TYPE}) | @Retention(RetentionPolicy.RUNTIME) | 高权账号可见性注解 | src/main/java/com/chua/starter/system/annotations/PrivilegedVisibility.java |
| @RequireStepUp | com.chua.starter.system.support.stepup | @Target({ElementType.METHOD, ElementType.TYPE}) | @Retention(RetentionPolicy.RUNTIME) | 标记「需要二次验证」的高危端点。 | src/main/java/com/chua/starter/system/support/stepup/RequireStepUp.java |
