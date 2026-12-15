# FlexBoot4 新业务模块开发 Skill 速查清单

> 完整全栈规范与可直接复制的 AI 提示词请优先参考工作区根目录 `../AGENTS.md` 与 `../PROMPT_NEW_BUSINESS_MODULE.md`。

生成或开发新业务模块 `<module>`（如 `order`）时，必须遵循以下原则：

## 1. 后端模块（`flexboot4/flexboot4-<module>-starter`）
- **依赖边界**：仅依赖 `:flexboot4-admin-kernel` 与自身三方库，**严禁直接依赖 `:flexboot4-admin-starter`**（用户上下文/配置/文件统一通过 `CurrentUserProvider`、`ConfigLookupService`、`FileManagerService` 等 kernel 接口注入）。
- **自动装配与测试**：提供 `@AutoConfiguration` + `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`，并补充 `*AutoConfigurationMetadataTest` 校验资源打包。
- **分层规范**：严禁 `@Autowired`、严禁注入 `*Impl`、严禁暴露 Entity 作为接口契约、严禁 Mapper 注解 SQL；自定义 `/api/admin/**` 接口必须显式声明 `@RequirePermission("...")` 或 `@RequirePermission(skip = true)`；Service 默认继承 `BaseServiceImpl`（无缓存），读多写少配置表继承 `CacheableBaseServiceImpl` + `@CacheConfig`。
- **Flyway 迁移与菜单 SQL**：
  - 提供 `src/main/resources/META-INF/flexboot4/flyway-module.properties`；
  - 分配独立全局版本段（内置已占用 `V1000`–`V4010`，新模块从 `V5000` 起），在 `src/main/resources/db/flexboot4-migration/<module>/postgresql/` 提供幂等 `Vx000__<module>_schema.sql` 与 `Vx010__<module>_menu_data.sql`（含 catalog/menu 与 button 权限码，不强行写入 `sys_role_menu`）。

## 2. 前端 Companion Package（`vue-vben-admin/packages/business/<module>-web`）
- **不再直接往宿主 `apps/web-antd/src/views` 或 `apps/web-antd/src/locales/langs` 堆业务页面与业务语言包**，业务页面、业务 API 与中英文语言包全部放入 `packages/business/<module>-web/`：
  - `src/index.ts`：通过 `@flexboot4/web-kit` 的 `defineFlexbootWebModule` 导出 `name`、`pages`、`componentKeys`、`locales`（含 `zh-CN` / `en-US`）。
  - `src/views/<module>/<page>/index.vue`：路径与后端 `menu_data.sql` 的 `component` 字段（`/<module>/<page>/index`）严格一致。
  - `src/api/...`：统一通过 `useFlexbootRequestClient()` 发起请求，禁止反向引用宿主 `#/`。
- **纯离线零外网约束**：
  - 禁止引入任何公网 CDN 资源、统计脚本或外网头像；
  - 图标**仅允许使用已离线打包的 4 套本地图标集**（`ant-design:*`、`carbon:*`、`lucide:*`、`mdi:*`）；
  - 使用 `IconPicker` 时必须保持 `autoFetchApi: false`。

## 3. 前后端联动注册与验收门禁
- 后端登记：`settings.gradle.kts`、`flexboot4-bom/build.gradle.kts`、`flexboot4-bootstrap/build.gradle.kts`、`Dockerfile`。
- 前端登记：`apps/web-antd/package.json`、`apps/web-antd/src/modules/registry.ts`、`apps/web-antd/src/modules/enabled.ts`、`scripts/check-flexboot-route-contract.mjs`。
- 必跑校验：
  - `./gradlew :flexboot4-<module>-starter:test :flexboot4-admin-starter:test --tests "com.yunlbd.flexboot4.architecture.StarterArchitectureRulesTest"`
  - `./gradlew :flexboot4-bootstrap:bootJar -Pflexboot4.modules=admin,<module> -x test`
  - `FLEXBOOT4_MODULES=admin,<module> pnpm --dir ../vue-vben-admin check:flexboot-routes`
  - `pnpm --dir ../vue-vben-admin check:dep && pnpm --dir ../vue-vben-admin -F @vben/web-antd run typecheck`
  - `FLEXBOOT4_MODULES=admin,<module> pnpm --dir ../vue-vben-admin build:antd`
