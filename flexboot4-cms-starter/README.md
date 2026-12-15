# flexboot4-cms-starter

`flexboot4-cms-starter` 提供 FlexBoot4 的 CMS 内容管理、多主题模板编辑与静态网站一键发布能力，当前包含：

- **站点配置（`cms_site`）**：站点名称、标语、域名、Logo/Favicon、SEO 元信息、页脚/备案号、当前启用主题与站点统计
- **栏目管理**：树形栏目、`CHANNEL`（列表频道）/`SINGLE_PAGE`（单页）类型、`slug` 与导航显隐
- **文章管理**：草稿 / 待审 / 驳回 / 已发布 / 已下线状态流转、置顶/推荐、SEO 字段、HTML 安全消毒、单篇及全站静态化
- **附件与标签管理**：CMS 文件上传、文章附件绑定、标签管理与关联统计
- **多主题模板管理 + 真实数据预览 + 全站静态构建与 ZIP 导出**：内置 `default`、`editorial`、`tech-dark` 3 套离线主题，支持主题切换、克隆自定义主题、重置内置主题与发布历史追踪
- **开箱即用示例数据**：内置 `V3030__cms_demo_data.sql` 与 `CmsDemoMediaInitializer`，启动即可体验完整 CMS 后台与静态站点效果
- **公开接口与静态站点托管**：`/api/public/cms/**` 与 `/static/cms-pages/**`

该 starter 使用 Spring Boot 标准自动装配入口加载 CMS 组件，并仅依赖 `flexboot4-admin-kernel` 提供的文件、配置与用户摘要契约（严禁直接依赖 `flexboot4-admin-starter`）。管理台组合运行时如需 RBAC、默认文件管理、配置读取和当前用户上下文，请在应用中显式引入 `flexboot4-admin-starter`，或提供等价 Bean 实现。

详细使用与部署说明见文档站：[CMS 建站与多主题指南](../docs/cms-module.md)。

## 模板管理与多主题能力

### 后端接口

- **站点配置**：
  - `GET /api/admin/cms/site`：获取站点配置
  - `PUT /api/admin/cms/site`：更新站点配置
  - `GET /api/admin/cms/site/stats`：获取站点内容统计
  - `POST /api/admin/cms/site/publish`：按当前启用主题一键发布全站
- **多主题管理**：
  - `GET /api/admin/cms/template/themes`：获取全部主题列表与激活状态
  - `POST /api/admin/cms/template/themes`：基于已有主题克隆新主题
  - `POST /api/admin/cms/template/themes/{themeCode}/activate`：启用主题（可选同时重新发布全站）
  - `DELETE /api/admin/cms/template/themes/{themeCode}`：删除自定义主题（内置与激活主题受保护）
- **模板文件与发布**：
  - `GET /api/admin/cms/template/tree?theme=...`：递归读取指定主题文件树
  - `GET /api/admin/cms/template/file?path=...&theme=...`：读取模板源码与元信息
  - `POST /api/admin/cms/template/file` / `PUT /api/admin/cms/template/file` / `DELETE /api/admin/cms/template/file`：新建、保存与删除模板文件
  - `POST /api/admin/cms/template/reset-defaults`：恢复内置主题默认文件
  - `POST /api/admin/cms/template/preview`：结合真实站点/栏目/文章数据渲染多场景预览（`INDEX`/`ARTICLE`/`CATEGORY`/`PAGE`/`TAGS`/`TAG`/`SEARCH`/`404`）
  - `POST /api/admin/cms/template/publish`：执行全站静态构建（`SITE_BUILD`）并生成 ZIP 归档
  - `GET /api/admin/cms/template/publish/history`：分页查询发布历史记录

### 前端页面

- 站点配置：`/cms/site/index`
- 栏目管理：`/cms/category/index`
- 文章管理：`/cms/article/index`
- 标签管理：`/cms/tag/index`
- 模板管理：`/cms/template/index`（多主题风格库 + 左侧文件树 + Monaco 明暗适配源码编辑 + 实时多场景 iframe 预览 + 发布历史）

### 模板与演示数据配置

```yaml
cms:
  render:
    output-dir: ${CMS_RENDER_OUTPUT_DIR:${user.home}/flexboot4-cms-pages}
    url-prefix: ${CMS_RENDER_URL_PREFIX:/static/cms-pages}
    auto-generate-on-approve: ${CMS_RENDER_AUTO_ON_APPROVE:true}
  template:
    root-dir: ${CMS_TEMPLATE_ROOT_DIR:${cms.render.output-dir}/templates/default}
    themes-dir: ${CMS_TEMPLATE_THEMES_DIR:}
    default-theme: default
    auto-init-default-theme: true
    asset-base-url: ${CMS_TEMPLATE_ASSET_BASE_URL:http://localhost:8080}
    publish-dir: ${CMS_TEMPLATE_PUBLISH_DIR:${cms.render.output-dir}/site-published}
  demo:
    seed-media-enabled: true
    auto-publish-on-first-boot: true
```

### 发布产物

全站发布成功后会生成：

- 静态站点目录：`${cms.template.publish-dir}/current`（默认通过 `/static/cms-pages/site-published/current/index.html` 访问）
- ZIP 包归档目录：`${cms.render.output-dir}/site-packages`
- 发布记录表：`cms_template_publish_record`（含主题编码 `theme_code`、发布模式、页面/文章/栏目统计与耗时）

## Flyway 数据库迁移

管理台应用引入 `flexboot4-admin-starter` 后，Admin Starter 会自动发现 CMS 模块声明，并把 CMS 的 Flyway 迁移目录合并到 `spring.flyway.locations`：

- 迁移目录：`src/main/resources/db/flexboot4-migration/cms/postgresql`
  - `V3000__cms_schema.sql`：CMS 基础表结构
  - `V3010__cms_menu_data.sql`：CMS 后台菜单与权限码
  - `V3020__cms_site_and_enhancements.sql`：站点配置表 `cms_site`、SEO/slug/静态地址等增强字段与站点管理菜单
  - `V3030__cms_demo_data.sql`：开箱即用初始化示例站点、栏目、文章与标签数据
  - `V3040__cms_multi_theme.sql`：多主题字段（`cms_site.active_theme`、`cms_template_publish_record.theme_code`）
- 模块声明：`src/main/resources/META-INF/flexboot4/flyway-module.properties`
- 详细规则：[数据库迁移与 Flyway](../docs/database-migration.md)

## API 路由前缀

- `/api/admin/cms/site`
- `/api/admin/cms/category`
- `/api/admin/cms/article`
- `/api/admin/cms/article-file`
- `/api/admin/cms/tag`
- `/api/admin/cms/article-tag`
- `/api/admin/cms/file`
- `/api/admin/cms/template`
- `/api/public/cms`
