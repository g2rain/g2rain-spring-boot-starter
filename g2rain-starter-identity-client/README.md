# g2rain-starter-identity-client

分布式 ID 生成客户端：优先 OpenFeign；无 Feign 时回退 HTTP Service 客户端。两种实现共用一套配置（`service-name`、`service-url`、`service-path`、`path-*`）；没有负载均衡时配 `service-url` 直连。

## 依赖引入

```xml
<dependency>
    <groupId>com.g2rain</groupId>
    <artifactId>g2rain-starter-identity-client</artifactId>
    <version>1.0.7</version>
</dependency>
```

### 按需配套

| 场景 | 引入 |
|------|------|
| Feign 调用 | `spring-cloud-starter-openfeign` |
| 无 Feign、用 HTTP Service | `spring-boot-starter-restclient`（建议同时 `spring-cloud-starter-loadbalancer`） |

两者都没有时不注册远程客户端，也不报错。无负载均衡时请配置 `g2rain.id.generator.service-url` 直连。
