# Flexboot4 Starter 架构说明

## 模块结构

flexboot4 采用 **Starter 架构**，清晰分离了库模块与内部聚合应用模块：

### 核心模块

- **flexboot4-core**: 纯 Java 共享库，无 Spring 依赖（含 `ApiResult`、`BusinessException`、`SearchDto`、`FileStorage` 契约等）
- **flexboot4-bom**: Bill of Materials，统一管理所有 `flexboot4-*` 模块版本（当前 `1.0.1-SNAPSHOT`）

### Starter 模块（可发布并按需引入）

- **flexboot4-admin-kernel**: Starter 公共底座，提供 `BaseEntity`、`BaseCrudController`、`EntityCrudController`、`BaseServiceImpl`、`CacheableBaseServiceImpl`、扩展点接口（`SecurityIgnoreUrlsCustomizer`、`DynamicTableNameResolver`）与基础自动装配
- **flexboot4-admin-starter**: 提供 RBAC、用户/角色/菜单/部门、JWT 认证鉴权、Flyway 多模块迁移合并、文件管理与操作日志等基础能力
- **flexboot4-cms-starter**: 提供 CMS 内容管理、模板管理与静态发布能力
- **flexboot4-media-starter**: 提供媒体处理能力（ZLMediaKit / GB28181）
- **flexboot4-sms4j-starter**: 提供多通道短信发送与厂商配置管理能力（基于 sms4j）

### 前端业务包

后端 starter 有对应的前端 companion package。`apps/web-antd` 是宿主壳，业务页面、业务 API 和模块语言包由 `packages/business/*` 提供：

| 后端 starter | 前端 companion package |
| --- | --- |
| `flexboot4-admin-starter` | `@flexboot4/admin-web` |
| `flexboot4-cms-starter` | `@flexboot4/cms-web` |
| `flexboot4-media-starter` | `@flexboot4/media-web` |
| `flexboot4-sms4j-starter` | `@flexboot4/sms4j-web` |

### 内部聚合应用模块

- **flexboot4-bootstrap**: 用于本仓库内部开发联调与根目录 `docker-compose.yml` 一键组装部署，不作为 Maven artifact 发布。支持通过 `-Pflexboot4.modules` 或 `FLEXBOOT4_MODULES` 按需装配 Starter。

### 依赖层级约定（请区分两种角色）

1. **可插拔业务 Starter 模块（如 `cms` / `media` / `sms4j` 或自研 `flexboot4-<module>-starter`）**：只依赖 `flexboot4-admin-kernel` 与自身三方库，**严禁直接依赖 `flexboot4-admin-starter`**（由 `StarterArchitectureRulesTest` 守护）；所需用户上下文、配置查询、文件管理通过 kernel 接口注入。
2. **最终可运行的业务系统应用工程（如 `flexboot4-bootstrap` 或外部新建 App 工程）**：**必须显式引入 `flexboot4-admin-starter`**（获得 RBAC、JWT、Flyway 多模块聚合、文件存储实现、操作日志），再按需引入所需业务 Starter。

## 外部业务项目使用方式

### 方式一：使用 BOM 统一管理版本（推荐）

先在 `flexboot4` 根目录发布到本地 Maven 仓库（或私服）：

```bash
./gradlew publishToMavenLocal
```

然后在外部业务项目的 `build.gradle.kts` 中引入：

```kotlin
plugins {
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
    java
}

repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    // 引入 BOM，统一版本管理
    implementation(platform("com.yunlbd:flexboot4-bom:1.0.1-SNAPSHOT"))

    // 必选：基础 RBAC 与后台底座
    implementation("com.yunlbd:flexboot4-admin-starter")

    // 按需引入业务 Starter（可选）
    // implementation("com.yunlbd:flexboot4-cms-starter")
    // implementation("com.yunlbd:flexboot4-media-starter")
    // implementation("com.yunlbd:flexboot4-sms4j-starter")

    // 如需启用 MinIO 对象存储（可选，默认使用本地文件存储）
    // runtimeOnly("io.minio:minio:9.0.4")
}
```

### 方式二：本地联调 Composite Build

当需要同时修改底座与业务项目时，在业务项目的 `settings.gradle.kts` 中加入：

```kotlin
includeBuild("../flexboot4")
```

### 外部业务启动类示例

```java
package com.example.yourapp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.yourapp.mapper") // 只需扫描业务自己的 Mapper 包
public class YourApplication {
    public static void main(String[] args) {
        SpringApplication.run(YourApplication.class, args);
    }
}
```

## 外部业务配置与扩展点

### 基础配置示例（`application.yml`）

```yaml
spring:
  datasource:
    url: jdbc:postgresql://127.0.0.1:5432/your_biz_db
    username: your_user
    password: your_password
  data:
    redis:
      host: 127.0.0.1
      port: 6379

security:
  ignore:
    # 业务白名单会自动追加到框架内置白名单之后，不会覆盖登录/文档等默认路径
    urls:
      - /api/public/**
    # 如业务接口使用 /api/biz/**，可纳入默认拒绝保护
    default-deny-prefixes:
      - /api/biz/
```

### 主要扩展点

- **白名单编程扩展**：注册 `SecurityIgnoreUrlsCustomizer` Bean，动态追加放行路径（例如 CMS Starter 借此注册静态发布路径）。
- **默认安全链 / 缓存 / 异常 / OpenAPI 覆盖**：`SecurityFilterChain`、`AuthenticationManager`、`CacheManager`、`GlobalExceptionHandler`、`OpenAPI` 均声明了 `@ConditionalOnMissingBean`，业务项目可按需自定义覆盖。
- **动态分表组合**：注册 `DynamicTableNameResolver` Bean，自动与框架操作日志季度分表组成责任链，互不覆盖。
- **Service 缓存按需开启**：业务 Service 默认继承 `BaseServiceImpl`（无强行缓存，安全适用事务/高频写表）；读多写少表可显式继承 `CacheableBaseServiceImpl` 并声明 `@CacheConfig(cacheNames = "...")`。
- **自定义权限码前缀**：业务 Controller 继承 `BaseCrudController` 后可覆写 `permissionPrefix()` 与 `maxListSize()`。
- **Flyway 迁移隔离**：框架内置迁移位于 `classpath:db/flexboot4-migration/<module>/postgresql`（版本号 `V1000`–`V4010`），外部业务应用 SQL 放 `classpath:db/migration` 即可自动合并执行。若业务 SQL 依赖 `sys_menu`、`sys_user` 等 Admin 基础表，**版本号应高于框架段（建议 `V10000__biz_init.sql` 起步）**；若上线后还会增量追加低版本段内置 Starter，请配置 `spring.flyway.out-of-order: true`（Docker profile 已默认开启）。
- **对象存储双桶策略（MinIO）**：
  - 私有桶（必选，`minio.bucket`）：生产/Docker 环境推荐开启 `flexboot4.file-storage.access-mode: proxy`（方案 A），对外统一返回短期 HMAC 签名接口 `/api/admin/file/access/{token}/preview.{ext}`，由后端从内网 MinIO 流式转发，无需对外暴露 MinIO `9000` 端口。
  - 公开桶（可选，`minio.public-bucket`）：留空即为纯私有桶；启用 CMS 静态发布等需永久公开 URL 场景时，可配置 `minio.public-bucket`、`minio.public-endpoint` 与 `minio.public-biz-types`（默认 `sys_user_avatar,cms`），对公开桶内联访问返回永久可缓存 URL（`expireAt=null`）。其中 Docker 部署推荐搭配前端 Nginx 只读反代设为 `/public-files`，本地直连开发默认设为 `${minio.endpoint}/${minio.public-bucket}`（`MinioFileStorage` 亦内置兜底，当 `public-endpoint` 与 `endpoint` 相同时自动补全 `/<public-bucket>`，防止出现 MinIO `InvalidBucketName`）。
- **Docker Compose 与 Linux 离线一键部署**：见 [离线一键部署与运维指南](offline-deployment.md) 及工作区根目录 `DEPLOY.md`、`scripts/offline/`（通过 `FLEXBOOT4_MODULES` 联动裁剪前后端模块，支持最大可用磁盘自动探测、Docker `data-root` 离线安装/迁移、默认纯前端离线 `file-viewer` 预览与可选 `kkfileview` 免重编切换）。
