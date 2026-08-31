## What is Cap Server Java?

Cap Server Java is a Java server implementation for the open-source [Cap](https://github.com/tiagozip/cap) CAPTCHA project.

It exposes a `CapServer` instance with three main operations:

1. `createChallenge`: Creates a challenge.
2. `redeemChallenge`: Redeems a solved challenge and returns a temporary credential.
3. `validateToken`: Validates the temporary credential.

## Features

- Spring Boot integration through `cap-server-spring-boot-starter`.
- In-memory and Redis storage for verification tokens and challenge replay-protection nonces.
- Default challenge/redeem flow compatible with Cap `0.1.56` format-1.

## Changelog

**Development**

- Adapt Cap `0.1.56` format-1 challenge/redeem protocol.
- Challenge state is now encoded in an HS256 JWT instead of being stored server-side.
- Add one-time challenge redemption through nonce consumption.
- Add required `cap.server.secret` configuration (minimum 16 bytes).
- Upgrade the example widget to `@cap.js/widget@0.1.56`.

> Cap 0.1.56 format-2 features (RSW / instrumentation) are optional extensions and are not implemented in this change. The default format-1 widget flow is supported.

**0.2.0**

- Issues #2
- Support Cap 0.1.25.

## Structure

```shell
cap-server-java
├── cap-server-bom                          BOM dependency management
├── cap-server-core                         Core implementation
├── cap-server-redis-spring-boot-starter    Redis Spring Boot starter
├── cap-server-redis-store                  Redis storage extension
├── cap-server-spring-boot-starter          Cap Server Spring Boot starter
└── cap-server-spring-boot-web-example      Usage example
```

## Usage

Run `cap-server-spring-boot-web-example`. By default it listens on port `8080`; open `http://localhost:8080/api/index.html` after startup.

### Configuration

```yaml
cap:
  server:
    # Required. At least 16 bytes. Use a high-entropy value in production and keep it identical across instances.
    secret: "change-this-to-a-random-secret"
    challenge-count: 50
    challenge-size: 32
    challenge-difficulty: 4
    challenge-expires-ms: 600000
    token-expires-ms: 1200000
    id-size: 16
    token-key-splitter: ":"
```

All properties except `secret` keep their existing defaults.

### Redis

Enable `cap-server-redis-spring-boot-starter` in the example module and update `src/main/resources/redisson.yml` with your Redis connection settings.
