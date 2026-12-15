# 模块文档索引

本文档是业务模块文档的统一入口。模块自己的 README 或专项文档保留在模块目录内，便于贴近代码维护；这里负责聚合导航和说明模块边界。

## 核心与公共底座

| 模块 | 定位 | 文档 |
| --- | --- | --- |
| `flexboot4-core` | 纯 Java 基础契约、DTO、工具 | 暂无独立文档 |
| `flexboot4-admin-kernel` | Starter 公共底座，CRUD、查询、转换、Excel、上下文 | [开发者指南](guide.md) |
| `flexboot4-bom` | 版本约束与依赖管理 | [Starter 架构](STARTER_ARCHITECTURE.md) |

## Admin

| 模块 | 定位 | 文档 |
| --- | --- | --- |
| `flexboot4-admin-starter` | RBAC、用户、角色、菜单、配置、文件、操作日志 | [Admin Starter README](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-admin-starter/README.md) |

相关专题：

- [权限设计](backend_permission_control_design.md)
- [Admin 认证与账号安全](admin-auth-security.md)
- [第三方登录集成与使用](admin-social-login.md)
- [OpenAPI 标签分组](API_TAG_GROUP_GUIDE.md)
- [通用查询](Mf基础功能.md)
- [CRUD 生成契约](crud_module_generator_contract.md)

## 业务 Starter

| 模块 | 定位 | 文档 |
| --- | --- | --- |
| `flexboot4-cms-starter` | CMS 站点配置、栏目文章、多主题模板、静态发布与初始化示例数据 | [CMS 建站与多主题](cms-module.md) / [CMS README](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-cms-starter/README.md) |
| `flexboot4-media-starter` | ZLMediaKit、GB28181、设备通道、分屏、国标级联 | [Media README](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-media-starter/README.md) |
| `flexboot4-sms4j-starter` | sms4j 厂商配置、动态刷新、短信能力 | [SMS4J Starter](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-sms4j-starter/SMS4J_STARTER.md) |

Media 专项文档：

- [Media 计划](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-media-starter/Media-PLAN.md)
- [Media 集成检查清单](https://github.com/airflowshu/flexboot4/blob/master/flexboot4-media-starter/MEDIA-INTEGRATION-CHECKLIST.md)

## 内部开发应用

| 模块 | 定位 | 文档 |
| --- | --- | --- |
| `flexboot4-bootstrap` | 聚合所有 starter 的本仓库联调应用 | [开发者指南](guide.md) |

## 前端 Companion Package 与前后端模块联动

前端与后端 starter 保持同样的模块边界。`vue-vben-admin/apps/web-antd` 只作为宿主壳，保留登录、布局、请求、权限指令、路由守卫、菜单拉取、fallback 与通用组件适配；业务页面、业务 API 与模块语言包放在对应的 `packages/business/*` 包中。

| 后端 starter | 前端 companion package | 前端包目录 |
| --- | --- | --- |
| `flexboot4-admin-starter` | `@flexboot4/admin-web` | `packages/business/admin-web` |
| `flexboot4-cms-starter` | `@flexboot4/cms-web` | `packages/business/cms-web` |
| `flexboot4-media-starter` | `@flexboot4/media-web` | `packages/business/media-web` |
| `flexboot4-sms4j-starter` | `@flexboot4/sms4j-web` | `packages/business/sms4j-web` |

当前已支持通过 **`FLEXBOOT4_MODULES` 单一环境变量**（默认 `admin,cms,media,sms4j`，`admin` 必选自动包含）在编译与 Docker Compose 构建期同时驱动前后端模块裁剪：

- 后端 `flexboot4-bootstrap/build.gradle.kts` 读取 `-Pflexboot4.modules` / `FLEXBOOT4_MODULES` 按需装配 Starter，并由 Flyway 自动联动对应 SQL 迁移；
- 前端 `apps/web-antd/vite.config.ts` 读取 `VITE_ENABLED_MODULES` / `FLEXBOOT4_MODULES`，构建期动态改写 `apps/web-antd/src/modules/enabled.ts`（模块注册表位于 `apps/web-antd/src/modules/registry.ts`），未启用模块及其重型依赖不会进入最终产物；
- 宿主内默认 `enabled.ts` 保留全量静态导入，用于 `vue-tsc`、`eslint` 与 `pnpm check:dep` 静态校验；仍采用 pnpm workspace 编译期集成，不做运行时远程加载。

前端模块与离线契约：

- 后端 Flyway 菜单脚本（`V*__*_menu_data.sql`）的 `component` 字段保持 `/module/page/index` 风格。
- 前端业务包通过 `@flexboot4/web-kit` 暴露 `pages`、`componentKeys`、`locales` 和可选 `install`。
- 宿主合并核心页面与 enabled modules 的页面映射后解析动态路由。
- 菜单管理的组件候选项来自当前 enabled modules，避免配置未集成模块的页面。
- 业务包 API 通过 `useFlexbootRequestClient()` 取得宿主注入的 request client，不反向依赖宿主 `#/api/request`。
- **纯离线零外网约束**：前端图标仅允许使用已离线打包的 `ant-design`、`carbon`、`lucide`、`mdi` 4 套本地图标集（`bootstrap.ts` 已禁用 Iconify 远端回源，`IconPicker` 保持 `autoFetchApi: false`），禁止引入任何外部 CDN/统计脚本。
- 后端菜单与前端页面的契约通过前端仓库 `pnpm check:flexboot-routes` 校验（自动解析各 Starter 的 `META-INF/flexboot4/flyway-module.properties` 并支持按 `FLEXBOOT4_MODULES` 过滤）。

### 新增可插拔业务模块登记清单

新增模块 `<module>` 时需同步登记以下 8 处：

1. `flexboot4/settings.gradle.kts`
2. `flexboot4/flexboot4-bom/build.gradle.kts`
3. `flexboot4/flexboot4-bootstrap/build.gradle.kts`
4. `flexboot4/Dockerfile`
5. `vue-vben-admin/apps/web-antd/package.json`
6. `vue-vben-admin/apps/web-antd/src/modules/registry.ts` 与 `enabled.ts`
7. `vue-vben-admin/scripts/check-flexboot-route-contract.mjs`
8. 工作区根目录 `docker-compose.yml`、`.env.example`、`DEPLOY.md`

## SQL 与初始化

数据库结构由 `flexboot4-admin-starter` 内置 Flyway 统一管理。业务 starter 只携带自己的迁移脚本和 `META-INF/flexboot4/flyway-module.properties` 声明；模块被引入 classpath 后，Admin 会自动把对应迁移目录合并到 `spring.flyway.locations`。

当前内置模块迁移入口：

- `flexboot4-admin-starter/src/main/resources/db/flexboot4-migration/admin/postgresql`
- `flexboot4-cms-starter/src/main/resources/db/flexboot4-migration/cms/postgresql`
- `flexboot4-media-starter/src/main/resources/db/flexboot4-migration/media/postgresql`
- `flexboot4-sms4j-starter/src/main/resources/db/flexboot4-migration/sms4j/postgresql`

开发阶段旧数据不要求兼容。若数据不符合当前契约，优先重建开发库或新增 Flyway 迁移修正数据，而不是在代码里保留旧兼容逻辑。详细规则见 [数据库迁移与 Flyway](database-migration.md)。
