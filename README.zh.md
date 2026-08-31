## 什么是 Cap Server Java?

Cap Server Java 是开源项目 [Cap](https://github.com/tiagozip/cap) 的 Java 服务端实现。

项目提供 `CapServer` 实例，对外暴露三个主要方法：

1. `createChallenge`：创建挑战
2. `redeemChallenge`：兑换挑战并返回临时凭证
3. `validateToken`：验证临时凭证

## 特点

- 提供 `cap-server-spring-boot-starter` Spring Boot 启动器
- 支持内存与 Redis 存储临时凭证和 challenge 防重放 nonce
- 默认 challenge/redeem 协议兼容 Cap `0.1.56` format-1

## 更新列表

**开发版本**

- 适配 [cap 0.1.56](https://github.com/tiagozip/cap/tree/widget%400.1.56) 的 format-1 challenge/redeem 协议
- challenge 改为 HS256 JWT，无需服务端保存 challenge 本体
- 增加 challenge token nonce 防重放
- 增加 `cap.server.secret`，至少 16 字节
- 示例 Widget 升级至 `@cap.js/widget@0.1.56`

> Cap 0.1.56 新增的 format-2（RSW / instrumentation）属于可选扩展协议，本次适配暂未实现；默认 format-1 Widget 流程可正常使用。

**0.2.0**

- Issues #2
- 适配 cap 0.1.25

## 结构介绍

```shell
cap-server-java
├── cap-server-bom                          bom 依赖管理
├── cap-server-core                         核心实现
├── cap-server-redis-spring-boot-starter    redis spring boot 启动器
├── cap-server-redis-store                  redis 存储扩展
├── cap-server-spring-boot-starter          cap server spring boot 启动器
└── cap-server-spring-boot-web-example      使用案例
```

## 使用案例

运行 `cap-server-spring-boot-web-example` 模块，默认监听 `8080` 端口。启动后访问 `http://localhost:8080/api/index.html`。

### 配置

```yaml
cap:
  server:
    # 必填。用于 challenge JWT 签名，至少 16 字节；生产环境请使用高熵随机值并在多实例间保持一致
    secret: "change-this-to-a-random-secret"
    challenge-count: 50
    challenge-size: 32
    challenge-difficulty: 4
    challenge-expires-ms: 600000
    token-expires-ms: 1200000
    id-size: 16
    token-key-splitter: ":"
```

除 `secret` 外，其余配置未设置时均使用默认值。

### 接入 Redis

在 `cap-server-spring-boot-web-example/pom.xml` 中启用 `cap-server-redis-spring-boot-starter`，并修改 `src/main/resources/redisson.yml` 为实际 Redis 配置即可。
