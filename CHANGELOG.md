# Changelog

## 1.0.7 — 待发布

- 依赖 `g2rain-common` 1.0.10，身份上下文支持访客 ID。
- web-infra 新增 `PrincipalHeaderInterceptor`（`com.g2rain.web.client`）：`RestClient` 出站主体头透传，先删除全部 `PrincipalHeaders` 再写入当前上下文主体头（无上下文时只删除），防止伪造；不自动装配，由调用内部服务的客户端显式挂载；`replace` 供按请求规格组装头的场景复用，`write` 供 MCP 等新建请求复用。
- Redis Binder 健康检查仅在 classpath 中有 Spring Boot Health 时装配，缺少时不再导致 Binder 自动配置加载失败。
- 新增 `ErrorRenderer` 机制，全局异常经渲染器输出，缺省仍为 HTTP 200 加 `Result`。
- `GlobalExceptionFilter` 的构造参数由 `ExceptionProcessor` 改为 `ErrorRenderers`（不兼容）。
- `IsolationErrorCode` 补语义类别。
- tracing-otel：OTLP 导出排除 `opentelemetry-exporter-sender-okhttp`，改用 `opentelemetry-exporter-sender-jdk`（JDK HttpClient），避免 okhttp 5（`okhttp-jvm`）与服务自带的 okhttp 4 同包冲突。

## 1.0.6 — 待发布

- 更新 Spring Boot 4.1.2、Spring Cloud 2025.1.4 与相关依赖版本声明。
- Feign 调试日志对主体名称、组织名称的副本解码，不修改原始传输 Header。
- 登录守卫要求主体 ID 为正数；ANONYMOUS 不再无条件放行，升级时需检查公开接口。
- 新增匿名会话相关登录守卫回归测试。
- **发布阻断**：2026-10-30 完整 verify 在 tracing-otel 模块编译失败，缺少 com.g2rain.common.concurrent 包。尚未正式发布。

详细变更、依赖清单与验证记录见 [v1.0.6 发布草稿](docs/releases/v1.0.6.md)。
