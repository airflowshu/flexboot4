# CMS 建站与多主题指南

`flexboot4-cms-starter`（前端 companion package：`@flexboot4/cms-web`）提供从内容管理到静态网站一键发布的全链路建站能力，内置离线多主题与开箱即用初始化示例数据。

## 核心能力概览

| 能力模块 | 后端路由前缀 | 前端页面组件 | 说明 |
| --- | --- | --- | --- |
| 站点配置 | `/api/admin/cms/site` | `/cms/site/index` | 站点名称、标语、域名、Logo/Favicon、SEO 元信息、页脚/备案号、当前主题与全站统计/一键发布 |
| 栏目管理 | `/api/admin/cms/category` | `/cms/category/index` | 树形栏目、`CHANNEL`（文章列表）/`SINGLE_PAGE`（单页）类型、`slug` 路由与导航显隐控制 |
| 文章管理 | `/api/admin/cms/article` | `/cms/article/index` | 草稿 / 待审 / 驳回 / 已发布 / 已下线状态机、置顶/推荐、SEO 字段、HTML 消毒、文章预览与单篇/全站静态化 |
| 附件与标签 | `/api/admin/cms/article-file`、`/api/admin/cms/tag` | 内嵌文章抽屉 / `/cms/tag/index` | 附件上传绑定与标签聚合统计 |
| 多主题模板与静态发布 | `/api/admin/cms/template` | `/cms/template/index` | 多主题风格库、文件树、Monaco 源码编辑（支持明暗主题）、真实数据多场景预览、全站构建与 ZIP 导出、发布历史 |
| 公开匿名接口 | `/api/public/cms` | 静态站点脚本调用 | 媒体访问 `/media/{fileId}` 与文章阅读计数 `/articles/{id}/view` |

## 多主题模板体系

CMS 内置 **3 套纯离线零外网静态站点主题**（位于 `classpath:cms-themes/`，首次启动自动释放至 `cms.template.themes-dir`，默认 `${user.home}/flexboot4-cms-pages/templates/`）：

| 主题编码 | 主题名称 | 风格定位 |
| --- | --- | --- |
| `default` | 现代科技蓝 | 清爽浅色卡片、顶部渐变 Hero、通用企业官网与技术文档站 |
| `editorial` | 杂志人文暖纸 | 暖纸米白底色、衬线标题与精致排印、适合专栏/博客/政企门户 |
| `tech-dark` | 极客深空 | 深空灰蓝底色、霓虹青高亮与等宽元信息、适合开发者门户与产品更新日志 |

### 主题管理与切换操作

- **在线编辑与多场景预览**：在「模板管理」左侧选择任意主题卡片后，可浏览并编辑该主题下的 `.html` / `.css` / `.js` / `.json` / `.svg` 文件；右侧实时预览支持使用当前数据库中的真实站点、栏目与文章数据渲染 `INDEX`、`ARTICLE`、`CATEGORY`、`PAGE`、`TAGS`、`TAG`、`SEARCH`、`404` 场景。
- **切换并启用主题**：点击「仅启用主题」仅更新 `cms_site.active_theme`；点击「启用并发布全站」会同步切换主题并立即重新构建静态站点。
- **克隆自定义主题**：支持基于任意内置或已有主题克隆新主题（通过 `POST /api/admin/cms/template/themes`），自定义主题可自由修改或删除；内置主题受保护不可删除，支持通过「重置内置模板」恢复默认文件。

## 全站静态构建与访问

执行全站发布（`POST /api/admin/cms/site/publish` 或 `POST /api/admin/cms/template/publish`，模式 `SITE_BUILD`）后，后端使用 Thymeleaf 结合数据库内容生成完整离线静态站：

- 静态站点输出目录：`${cms.template.publish-dir}/current`（默认 `${user.home}/flexboot4-cms-pages/site-published/current`）
- 历史归档 ZIP 目录：`${cms.render.output-dir}/site-packages`
- 内置静态托管访问地址：`http://localhost:8080/static/cms-pages/site-published/current/index.html`（由 `CmsPageResourceConfig` 映射并自动注册匿名放行白名单）
- 生成页面清单：首页 `index.html`、各栏目页 `category/<slug>.html`、文章详情页 `article/<slug>.html`、单页 `page/<slug>.html`、标签汇总 `tags.html`、各标签页 `tag/<id>.html`、客户端离线检索 `search.html` 与 `search-index.json`、`sitemap.xml` 及 `404.html`。

## 开箱即用初始化示例数据

为方便新项目启动后即刻体验完整的 CMS 后台与静态站点效果，`flexboot4-cms-starter` 已将演示数据纳入 Flyway 迁移与启动初始化链路：

- **SQL 初始化数据**（`V3030__cms_demo_data.sql`）：预置默认站点配置、栏目树（技术动态、架构专栏、通知公告、关于我们单页）、多篇完整排版文章与标签关联（幂等 `ON CONFLICT DO NOTHING`）。
- **示例封面与附件自动初始化**（`CmsDemoMediaInitializer`）：应用就绪后（`ApplicationReadyEvent`）自动将内置 SVG 封面与 Markdown 示例附件写入当前激活的文件存储（`bizType = "cms"`）并绑定到演示文章；首次启动且尚无成功发布记录时自动生成一版默认静态站点。

若生产环境不需要自动生成示例媒体或首次自动建站，可通过配置关闭：

```yaml
cms:
  demo:
    seed-media-enabled: false
    auto-publish-on-first-boot: false
```

## 关键配置与本地 MinIO 双桶说明

### CMS 相关配置

```yaml
cms:
  render:
    output-dir: ${CMS_RENDER_OUTPUT_DIR:${user.home}/flexboot4-cms-pages}
    url-prefix: ${CMS_RENDER_URL_PREFIX:/static/cms-pages}
    auto-generate-on-approve: ${CMS_RENDER_AUTO_ON_APPROVE:true}
  template:
    root-dir: ${CMS_TEMPLATE_ROOT_DIR:${cms.render.output-dir}/templates/default}
    themes-dir: ${CMS_TEMPLATE_THEMES_DIR:} # 留空时自动取 root-dir 的父目录
    default-theme: default
    auto-init-default-theme: true
    asset-base-url: ${CMS_TEMPLATE_ASSET_BASE_URL:http://localhost:8080}
    publish-dir: ${CMS_TEMPLATE_PUBLISH_DIR:${cms.render.output-dir}/site-published}
  demo:
    seed-media-enabled: true
    auto-publish-on-first-boot: true
```

### MinIO 公开桶配置（CMS 封面与公开附件）

CMS 上传的封面与附件使用 `bizType = cms`，当配置了 `minio.public-bucket`（默认 `flexboot4-public`）时会自动路由到公开桶并开放只读策略，内联预览返回永久可缓存 URL（`expireAt = null`）：

- **本地开发直连 MinIO**（`flexboot4-bootstrap/src/main/resources/application.yml` 默认配置）：

```yaml
minio:
  endpoint: ${MINIO_ENDPOINT:http://localhost:9000}
  bucket: flexboot4-files
  public-bucket: flexboot4-public
  public-endpoint: ${MINIO_PUBLIC_ENDPOINT:${minio.endpoint}/${minio.public-bucket}}
  secure: false
```

> `public-endpoint` 必须指向公开桶根路径（例如 `http://localhost:9000/flexboot4-public` 或 Nginx 只读反代前缀 `/public-files`）。若直接设为 `http://localhost:9000` 而未带桶名，MinIO 会将对象键首段租户 ID 当作桶名导致 `InvalidBucketName`；`MinioFileStorage` 已内置兜底保护，在检测到 `public-endpoint` 与原始 `endpoint` 相等时自动补全 `/<public-bucket>`。

- **Docker Compose 生产部署**：通过前端 Nginx `/public-files/` 仅放行 `GET`/`HEAD` 反代到内网 `http://minio:9000/flexboot4-public/`，配置 `MINIO_PUBLIC_ENDPOINT=/public-files`，无需对外暴露 MinIO `9000` 端口。若业务系统无需公开桶，将 `MINIO_PUBLIC_BUCKET` 留空即可自动回退为纯私有桶 + 后端签名代理模式。关于容器外宿主机目录直接覆盖 CMS 模板与 Linux 离线一键交付方案，详见 [Linux 离线一键部署与运维指南](offline-deployment.md)。
