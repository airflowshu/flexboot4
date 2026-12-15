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
- **Selective Bootstrap BootJar**: `./gradlew :flexboot4-bootstrap:bootJar -Pflexboot4.modules=admin,cms -x test` (also reads `FLEXBOOT4_MODULES` env var; `admin` is always included)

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
- **flexboot4-bootstrap**: Internal assembly application for local integration testing and Docker Compose deployment (not published). Selects starter dependencies via `-Pflexboot4.modules` / `FLEXBOOT4_MODULES`.

### Dependency Boundaries (Starter vs Application)
- **Reusable business starters (`flexboot4-<module>-starter`)**: MUST depend only on `:flexboot4-admin-kernel` and their own third-party libraries. **NEVER depend directly on `:flexboot4-admin-starter`** (enforced by `StarterArchitectureRulesTest`). Inject kernel contracts (`CurrentUserProvider`, `ConfigLookupService`, `FileManagerService`, `SecurityIgnoreUrlsCustomizer`, `DynamicTableNameResolver`) instead.
- **Executable applications (`flexboot4-bootstrap` or external business apps)**: MUST explicitly include `flexboot4-admin-starter` (providing RBAC, JWT security, Flyway multi-module discovery, file storage implementations, oper logs) plus whichever optional business starters are needed.

### Flyway & Database Migration Conventions
- Global version segments (PostgreSQL): Admin `V1000`–`V1999`, SMS4J `V2000`–`V2999`, CMS `V3000`–`V3999`, Media `V4000`–`V4999`; allocate `V5000+` for new built-in starters and `V10000+` for external business app migrations under `classpath:db/migration` (so they run after `V1000__admin_core_schema.sql`).
- Every starter with SQL must ship `META-INF/flexboot4/flyway-module.properties` and `db/flexboot4-migration/<module>/postgresql/Vx000__<module>_schema.sql`, `Vx010__<module>_menu_data.sql` (idempotent `IF NOT EXISTS` / `ON CONFLICT`).
- Optional business starters only insert `sys_menu` (catalog/menu/button); do not force-grant `sys_role_menu`. Menu `component` paths must match `vue-vben-admin/packages/business/<module>-web/src/views/...` (verified by `pnpm --dir ../vue-vben-admin check:flexboot-routes`).
- Docker profile (`application-docker.yml`) enables `spring.flyway.out-of-order: true` to support incrementally adding starters on existing databases.

### File Storage (MinIO Dual-Bucket Strategy)
- Always upload and resolve URLs via `FileManagerService`; never hardcode MinIO `endpoint/bucket/objectKey`.
- **Private bucket (required, `minio.bucket`)**: Docker/production uses Option A (`flexboot4.file-storage.access-mode=proxy`), issuing short-lived HMAC signed URLs (`/api/admin/file/access/{token}/preview.{ext}`) streamed by backend from internal MinIO (`http://minio:9000`) without exposing port `9000`.
- **Public bucket (optional, `minio.public-bucket`)**: Leave empty for pure private-bucket mode. When configured alongside `minio.public-endpoint` (e.g., `/public-files` via read-only Nginx proxy) and `minio.public-biz-types` (default `sys_user_avatar,cms`), inline access (`attachment=false`) returns permanent cacheable URLs (`expireAt=null`) suitable for CMS static publishing, while `attachment=true` still uses signed proxy download.

### Registering a New Business Starter (`<module>`)
1. `settings.gradle.kts` (`include(":flexboot4-<module>-starter")`)
2. `flexboot4-bom/build.gradle.kts` (BOM constraint)
3. `flexboot4-bootstrap/build.gradle.kts` (`supportedModules` + conditional dependency)
4. `Dockerfile` (`COPY flexboot4-<module>-starter ./flexboot4-<module>-starter`)
5. Companion frontend package in `../vue-vben-admin/packages/business/<module>-web` + `apps/web-antd/package.json` + `apps/web-antd/src/modules/{registry,enabled}.ts` + `scripts/check-flexboot-route-contract.mjs` (see workspace root `AGENTS.md` and `PROMPT_NEW_BUSINESS_MODULE.md`).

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
