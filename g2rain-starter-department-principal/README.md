# g2rain-starter-department-principal

登录态构建时从部门服务拉取部门路径，写入 Principal。Feign 与 HTTP Service 两种实现共用一套配置（`service-name`、`service-url`、`service-path`、`path-business`）；没有负载均衡时配 `service-url` 直连。

## 依赖引入

```xml
<dependency>
    <groupId>com.g2rain</groupId>
    <artifactId>g2rain-starter-department-principal</artifactId>
    <version>1.0.7</version>
</dependency>
```

### 按需配套

| 场景 | 引入 |
|------|------|
| Feign 调用 | `spring-cloud-starter-openfeign` |
| 无 Feign、用 HTTP Service | `spring-boot-starter-restclient`（建议同时 `spring-cloud-starter-loadbalancer`） |

两者都没有时不注册远程客户端，也不报错。无负载均衡时请配置 `g2rain.principal.department.service-url` 直连。
