# AGENTS.md — spring-support-api-starter

> **模块边界与依赖铁律：[`../规则.md`](../规则.md)（`D:\ch\project\规则.md`），动手前必须先读并遵守。违反 R1/R2 = S0 严重 bug。**
> 全局规则：`C:\Users\Administrator\.config\opencode\AGENTS.md`；源码编辑红线：`C:\Users\Administrator\.agents\GLOBAL-SOURCE-EDITING-RULES.md`。

## 本仓库定位

对外 API / 契约层，依赖 `spring-support-parent`。**只放契约与装配，不放业务实现。**

## 三条铁律（摘要，全文以 `规则.md` 为准）

1. **R1 禁止业务穿插**：A 依赖 B，A 里不得再实现 B 的业务。
2. **R2 禁止穿透持久层**：不得 `import` 其它业务模块的 `*.mapper`，不得直接读写别人的表。
3. **R3 搬接口 ≠ 搬业务**：业务 = 规则 + 约束 + 级联 + 事务 + 编排。

## 分层方向

`spring-support-api-*` → `spring-support-parent` → `utils-*`。本层只能向下依赖，能力优先取用底层已有工具。

## 渠道口径

渠道管理整体属于 `spring-support-account-starter`；`spring-support-ai-starter` 只是 `FreeChatClient` 消费方。本层只做装配，不实现渠道规则。

## 交付闸门

`grep` 跨模块持久层引用 = 0；`mvn -o -q compile -DskipTests` EXIT=0；编码 `BOM=0 / U+FFFD=0`。任一项不满足不得声称完成。

## 提交

只提交自己的文件，避开其它会话的在途改动。
