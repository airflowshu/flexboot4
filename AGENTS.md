# FlexBoot4 Agent Guidelines

This document provides essential information for AI agents working in the FlexBoot4 repository. It outlines the build system, architecture, and coding standards required to maintain consistency across the project.

## Build and Test Commands

FlexBoot4 is a multi-module Gradle project (Java 25, Spring Boot 4.2.0). Always run commands from the project root using the Gradle wrapper.

### Project-wide Commands
- **Build all modules**: `./gradlew build`
- **Clean and rebuild**: `./gradlew clean build`
- **Run all tests**: `./gradlew test`
- **Publish Starters to Maven Local**: `./gradlew publishToMavenLocal`
- **Run Bootstrap (All-in-one local dev)**: `SPRING_PROFILES_ACTIVE=local ./gradlew :flexboot4-bootstrap:bootRun --args='--spring.profiles.active=local'`

### Targeted Testing
- **Single module tests**: `./gradlew :flexboot4-admin-starter:test`
- **Single test class**: `./gradlew :flexboot4-admin-starter:test --tests "com.yunlbd.flexboot4.architecture.StarterArchitectureRulesTest"`

## Architecture & Module Structure

- **flexboot4-bom**: Gradle `java-platform` BOM pinning all `flexboot4-*` artifact versions (`1.0.1-SNAPSHOT`).
- **flexboot4-core**: Pure Java foundation library (`ApiResult`, `BusinessException`, `SearchDto`, `FileStorage` contracts, utilities). No Spring Boot dependencies.
- **flexboot4-admin-kernel**: Shared starter base (`BaseEntity`, `BaseCrudController`, `EntityCrudController`, `BaseServiceImpl`, `CacheableBaseServiceImpl`, `CrudFieldPolicy`, `DefaultQueryWrapperBuilder`, extension hooks `SecurityIgnoreUrlsCustomizer` & `DynamicTableNameResolver`).
- **flexboot4-admin-starter**: Management backend starter (RBAC, Spring Security + JWT, Flyway module discovery, local/optional MinIO storage, system config, dict, oper logs, monitor).
- **flexboot4-cms-starter**: CMS content, template, and static publishing starter.
- **flexboot4-media-starter**: ZLMediaKit / GB28181 media starter.
- **flexboot4-sms4j-starter**: Multi-channel SMS starter powered by sms4j.
- **flexboot4-bootstrap**: Internal assembly application for local integration testing (not published).

### Layering Conventions
- **Controller**:
  - High-risk resources (`SysUser`, `SysRole`, `SysMenu`, `SysConfig`, `SysFile`) MUST extend `BaseCrudController<S, E, String, CreateReq, UpdateReq, ListVO, DetailVO>` with explicit MapStruct `CrudMapper`, `CrudFieldPolicy`, and `ExportRow`.
  - Low-risk simple tables may extend `EntityCrudController<S, E, String, CreateReq, UpdateReq, ListVO, DetailVO>`.
  - Override `permissionPrefix()` when the permission prefix differs from the entity simple name.
  - Never expose Entity directly in Controller requests or responses.
- **Service**:
  - Interface `${Entity}Service` extends `IExtendedService<T>`.
  - Default implementation `${Entity}ServiceImpl` extends `BaseServiceImpl<M, T>` (**non-cached** by default — safe for high-write/transactional business tables).
  - For read-heavy configuration/metadata tables, extend `CacheableBaseServiceImpl<M, T>` and declare `@CacheConfig(cacheNames = "...")`.
- **Mapper**: Interface `${Entity}Mapper` extends `BaseMapper<T>` with `@Mapper`.
- **Entity**: Extends `BaseEntity`. Use MyBatis-Flex annotations (`@Table`, `@Column`, `@Id`, `@Relation*`).
- **Exceptions**: Throw `BusinessException` for business rule errors; validation errors (`@Valid`) are automatically formatted by `GlobalExceptionHandler`.

## Code Style Guidelines

- **Java 25**: Use `record`, `sealed`, pattern matching, and modern standard library APIs.
- **Lombok**: Use `@Data`, `@SuperBuilder`, `@RequiredArgsConstructor`.
- **Dependency Injection**: ALWAYS use constructor injection. **NEVER use `@Autowired` anywhere in production code** (enforced by `StarterArchitectureRulesTest`).
- **No Concrete Impl Injection**: Depend on service interfaces, never inject `*Impl` types.
- **Security**:
  - Built-in public routes live in `IgnoreUrlsConfig.DEFAULT_URLS`; business apps append public routes via `security.ignore.urls` or `SecurityIgnoreUrlsCustomizer` without overwriting defaults.
  - Default-deny prefixes are configured via `security.ignore.default-deny-prefixes` (default `/api/admin/`).
  - Every custom `/api/admin/**` controller method MUST declare `@RequirePermission("...")` or `@RequirePermission(skip = true)`.
- **Versions**: Manage third-party dependency versions in `gradle/libs.versions.toml` — never hardcode versions in submodule `build.gradle.kts`.
