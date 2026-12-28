# g2rain-starter-http-service

服务间 HTTP 出站调用基础设施：HTTP Service 契约分组配置、主体透传、请求日志、失败结果转换，以及协议级 `RestClient` / `WebClient` 构建器工厂。

本模块**不管**服务端是 webmvc 还是 webflux；所有依赖均为 optional，按需启用。

## 依赖引入

```xml
<dependency>
    <groupId>com.g2rain</groupId>
    <artifactId>g2rain-starter-http-service</artifactId>
    <version>1.0.7</version>
</dependency>
```

本模块所有依赖均为 optional。服务至少引入 `spring-boot-starter-restclient` 或 `spring-boot-starter-webclient` 之一，本模块才会生效（`spring-web` 由它们带入）。需要按服务名调用时引入 `spring-cloud-starter-loadbalancer`；不引入时只能用直连地址。

| 能力 | 引入 |
|------|------|
| RestClient 契约分组 / `InternalHttpClients` | `spring-boot-starter-restclient` |
| WebClient 契约分组 / `InternalWebClients` | `spring-boot-starter-webclient` |
| 按服务名负载均衡（分组与协议工厂） | `spring-cloud-starter-loadbalancer` |

## 公开类型

| 类型 | 说明 |
|------|------|
| `PrincipalHeaderInterceptor` | RestClient 主体请求头透传 |
| `InternalHttpClients` | 每次新的已挂（可选 LB）/ 主体 / 日志的 `RestClient.Builder` |
| `InternalWebClients` | 每次新的已挂（可选 LB）/ 日志的 `WebClient.Builder`（无主体透传） |
