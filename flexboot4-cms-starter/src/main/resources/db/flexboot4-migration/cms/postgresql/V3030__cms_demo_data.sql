-- CMS 模块官方演示初始化数据（幂等：仅在缺失时插入，不覆盖用户修改）

-- 1. 默认站点配置
INSERT INTO cms_site (
    id, site_name, site_subtitle, site_url, seo_keywords, seo_description,
    copyright, icp_number, theme_color, page_size,
    hero_title, hero_subtitle, hero_cta_text, hero_cta_url,
    footer_links_json, auto_publish_site_on_approve, status,
    create_by, last_modify_by, remark
)
VALUES (
    'cms_site_default',
    'FlexBoot4 数字化门户',
    '企业级 Java 25 + Vue 3 模块化全栈内容与静态建站平台',
    '',
    'FlexBoot4,Java 25,Spring Boot 4,Vue 3,CMS,静态网站发布',
    '基于 FlexBoot4 内容管理底座构建的离线静态门户网站，支持栏目编排、富文本排版、审核发布与一键静态化部署。',
    'Copyright © 2026 FlexBoot4 Studio. All rights reserved.',
    '京ICP备2026000001号-1',
    '#2563eb',
    6,
    '内容驱动 · 一键构建高性能静态网站',
    '在后台优雅地管理栏目、富文本文章、标签与附件；经过审核流与 Thymeleaf 静态引擎，一键发布纯离线、高可用、零外部依赖的现代企业官网与技术门户。',
    '浏览技术专栏',
    'category/tech/index.html',
    '[{"title":"快速导航","links":[{"label":"首页","url":"index.html"},{"label":"新闻动态","url":"category/news/index.html"},{"label":"技术专栏","url":"category/tech/index.html"},{"label":"客户案例","url":"category/cases/index.html"}]},{"title":"资源中心","links":[{"label":"产品文档","url":"category/docs/index.html"},{"label":"全部标签","url":"tags/index.html"},{"label":"站内搜索","url":"search/index.html"},{"label":"关于我们","url":"category/about/index.html"}]},{"title":"站点订阅","links":[{"label":"站点地图 (Sitemap)","url":"sitemap.xml"},{"label":"RSS 订阅","url":"rss.xml"}]}]',
    TRUE,
    1,
    '1',
    '1',
    '脚手架默认初始化站点配置'
)
ON CONFLICT (id) DO NOTHING;

-- 2. 演示二级树形栏目（9 个栏目）
INSERT INTO cms_category (
    id, parent_id, category_name, category_code, description,
    sort_order, status, show_in_nav, template_name, create_by, last_modify_by, remark
)
VALUES
('cms_cat_news', NULL, '新闻动态', 'news', '了解平台最新产品动态、版本公告与行业趋势洞察。', 1, 1, TRUE, 'category.html', '1', '1', '根栏目-新闻动态'),
('cms_cat_tech', NULL, '技术专栏', 'tech', '深入解析 Java 25、Spring Boot 4、Vue 3 与前后端解耦架构实践。', 2, 1, TRUE, 'category.html', '1', '1', '根栏目-技术专栏'),
('cms_cat_cases', NULL, '客户案例', 'cases', '覆盖政务服务、智慧园区与企业数字门户的落地实践案例。', 3, 1, TRUE, 'category.html', '1', '1', '根栏目-客户案例'),
('cms_cat_docs', NULL, '产品文档', 'docs', '开发指南、Docker 离线部署手册与运维最佳实践文档。', 4, 1, TRUE, 'category.html', '1', '1', '根栏目-产品文档'),
('cms_cat_about', NULL, '关于我们', 'about', '认识 FlexBoot4 研发理念、模块化底座架构与团队愿景。', 5, 1, TRUE, 'page.html', '1', '1', '单页栏目-关于我们'),
('cms_cat_news_company', 'cms_cat_news', '公司动态', 'company-news', '官方版本发布、功能里程碑与社区活动快讯。', 1, 1, TRUE, 'category.html', '1', '1', '子栏目-公司动态'),
('cms_cat_news_industry', 'cms_cat_news', '行业洞察', 'industry-insights', '静态建站、信创全栈与政企信息化演进趋势观察。', 2, 1, TRUE, 'category.html', '1', '1', '子栏目-行业洞察'),
('cms_cat_tech_arch', 'cms_cat_tech', '架构设计', 'architecture', 'Starter 边界隔离、Flyway 分段治理与多桶存储设计。', 1, 1, TRUE, 'category.html', '1', '1', '子栏目-架构设计'),
('cms_cat_tech_fe', 'cms_cat_tech', '前端工程', 'frontend', 'Vue 3 Monorepo、按需模块构建与离线资产规范。', 2, 1, TRUE, 'category.html', '1', '1', '子栏目-前端工程')
ON CONFLICT (id) DO NOTHING;

-- 3. 演示标签（8 个标签）
INSERT INTO cms_tag (
    id, tag_name, tag_color, use_count, create_by, last_modify_by, remark
)
VALUES
('cms_tag_java25', 'Java 25', '#2563eb', 0, '1', '1', 'Java 25 LTS 服务端特性'),
('cms_tag_sb4', 'Spring Boot 4', '#16a34a', 0, '1', '1', 'Spring Boot 4 自动装配与生态'),
('cms_tag_vue3', 'Vue 3', '#0d9488', 0, '1', '1', 'Vue 3 Composition API 与 Monorepo'),
('cms_tag_ssg', '静态建站', '#7c3aed', 0, '1', '1', 'Thymeleaf SSG 静态网站发布'),
('cms_tag_arch', '模块化架构', '#ea580c', 0, '1', '1', 'Kernel 与 Starter 分层架构'),
('cms_tag_cloud', '云原生部署', '#0284c7', 0, '1', '1', 'Docker Compose 与 MinIO 部署'),
('cms_tag_practice', '最佳实践', '#db2777', 0, '1', '1', '生产实践与研发规范'),
('cms_tag_release', '版本发布', '#ca8a04', 0, '1', '1', '版本更新与功能公告')
ON CONFLICT (id) DO NOTHING;

-- 4. 演示文章（12 篇：8 PUBLISHED / 2 PENDING / 1 DRAFT / 1 REJECTED）
INSERT INTO cms_article (
    id, title, slug, category_id, author, summary, content,
    view_count, like_count, status, publish_time, reviewer_id, review_time, review_comment,
    is_top, is_recommend, source, seo_keywords, seo_description, sort_order,
    create_by, last_modify_by, create_time, last_modify_time, remark
)
VALUES
(
    'cms_art_001',
    'FlexBoot4 v1.1 CMS 静态站点引擎正式发布：从数据管理到离线官网一键交付',
    'flexboot4-cms-static-site-release',
    'cms_cat_news_company',
    'FlexBoot4 核心团队',
    '全新数据驱动静态网站发布引擎上线，打通后台栏目、富文本文章、标签、附件与 Thymeleaf 全站静态化闭环，支持同源直访与 ZIP 离线分发。',
    '<h2>核心能力一览</h2><p>在企业门户与内网知识展示场景中，内容维护的高效性与前端访问的稳定性同等重要。FlexBoot4 CMS 静态站点引擎将<strong>后台内容管理</strong>与<strong>全站静态化构建（SSG）</strong>深度融合，实现“一次编写、审核发布、全站静态交付”。</p><ul><li><strong>全站静态渲染</strong>：自动生成首页、多级栏目分页页、单页栏目、文章详情页、标签聚合页及纯静态站内搜索页。</li><li><strong>自包含离线资产</strong>：发布时自动收集封面图、正文内嵌图片与文章附件并打包进静态目录，摆脱运行时签名过期或内网隔离限制。</li><li><strong>在线可视化模板工作台</strong>：支持直接在后台编辑 HTML/CSS/JS 模板，结合真实数据库数据进行实时预览。</li></ul><blockquote><p>所有静态产物均采用纯相对路径组织，既可直接通过 <code>/static/cms-pages/site-published/current/index.html</code> 访问，也可下载 ZIP 包解压部署至任意 Nginx 或对象存储。</p></blockquote><h3>快速体验流程</h3><ol><li>在「站点设置」维护网站名称、主题色与 Hero 标语；</li><li>在「文章管理」使用富文本编辑器撰写内容并上传封面与附件；</li><li>审核或发布文章后点击「一键发布静态站点」，即可预览全新静态官网。</li></ol>',
    328, 42, 'PUBLISHED', now() - interval '1 day', '1', now() - interval '1 day', '准予发布，设为全站置顶',
    TRUE, TRUE, 'FlexBoot4 官方博客', 'FlexBoot4,CMS,静态站点生成,Thymeleaf,离线官网', '了解 FlexBoot4 v1.1 全新数据驱动静态站点发布引擎的核心能力与使用流程。', 1,
    '1', '1', now() - interval '2 days', now() - interval '1 day', '示例文章01'
),
(
    'cms_art_002',
    '深入理解 FlexBoot4 Kernel 与业务 Starter 的依赖边界治理',
    'flexboot4-kernel-starter-architecture',
    'cms_cat_tech_arch',
    '架构组 · 林致远',
    '解析如何通过 admin-kernel 契约接口与 ArchUnit 架构规则测试，防止业务模块反向耦合管理台实现细节。',
    '<h2>为什么要拆分 Kernel 与 Starter</h2><p>随着业务模块（CMS、Media、SMS4J）的演进，如果所有模块都直接依赖 <code>admin-starter</code>，不仅会引入过重的传递依赖，还会导致循环引用与安全配置失控。</p><h3>三项核心契约</h3><table><thead><tr><th>内核接口</th><th>职责定位</th><th>典型使用场景</th></tr></thead><tbody><tr><td><code>CurrentUserProvider</code></td><td>读取当前登录用户与权限码</td><td>文章分页数据权限隔离、记录审核人</td></tr><tr><td><code>FileManagerService</code></td><td>统一文件上传、签名与流读取</td><td>文章封面上传、静态站点导出附件实体</td></tr><tr><td><code>SecurityIgnoreUrlsCustomizer</code></td><td>声明模块匿名访问路由</td><td>放行 <code>/static/cms-pages/**</code> 与公开媒体接口</td></tr></tbody></table><pre><code class="language-java">@Bean\npublic SecurityIgnoreUrlsCustomizer cmsPageIgnoreUrlsCustomizer() {\n    return urls -&gt; urls.add("/static/cms-pages/**");\n}</code></pre><p>配合 <code>StarterArchitectureRulesTest</code> 在 CI 构建阶段自动拦截 <code>@Autowired</code> 与跨包实现类依赖，从机制上保证底座长期可演进。</p>',
    256, 31, 'PUBLISHED', now() - interval '2 days', '1', now() - interval '2 days', '架构清晰，推荐首页展示',
    FALSE, TRUE, '技术研发中心', 'Kernel,Starter,架构治理,Java 25,Spring Boot 4', '解析 FlexBoot4 如何通过 admin-kernel 契约实现业务 Starter 的低耦合扩展。', 2,
    '1', '1', now() - interval '3 days', now() - interval '2 days', '示例文章02'
),
(
    'cms_art_003',
    '基于 FLEXBOOT4_MODULES 的前后端单一开关联动裁剪实践',
    'flexboot4-modules-single-switch-build',
    'cms_cat_tech_fe',
    '前端组 · 陈语墨',
    '通过环境变量 FLEXBOOT4_MODULES 在 Gradle 编译、Flyway SQL 合并与 Vite 构建期同步按需裁剪业务模块。',
    '<h2>一套开关同时驱动前后端构建</h2><p>在实际项目交付时，不同客户往往只需要启用部分能力。例如仅需要基础管理台与门户发布时，只需配置：</p><pre><code class="language-bash">FLEXBOOT4_MODULES=admin,cms</code></pre><h3>三条链路协同生效</h3><ul><li><strong>后端 Gradle 装配</strong>：<code>flexboot4-bootstrap</code> 仅引入已启用模块对应的 Starter JAR。</li><li><strong>Flyway 模块发现</strong>：<code>FlexBoot4AdminEnvironmentListener</code> 自动扫描类路径下的 <code>META-INF/flexboot4/flyway-module.properties</code>，只执行已启用模块的迁移脚本。</li><li><strong>前端 Vite 虚拟替换</strong>：<code>vite.config.ts</code> 在构建期动态重写 <code>src/modules/enabled.ts</code>，关闭 <code>cms</code> 时连同 <code>monaco-editor</code> 一并从产物体积中移除。</li></ul><p>同时通过 <code>pnpm check:flexboot-routes</code> 静态比对后端菜单 SQL 与前端视图文件，彻底杜绝线上 404 路由。</p>',
    189, 24, 'PUBLISHED', now() - interval '3 days', '1', now() - interval '3 days', '通过',
    FALSE, TRUE, '前端工程专栏', 'FLEXBOOT4_MODULES,Vite,Monorepo,按需构建', '介绍 FlexBoot4 如何用一个环境变量联动控制后端 Starter、Flyway 与前端 Vite 打包。', 3,
    '1', '1', now() - interval '4 days', now() - interval '3 days', '示例文章03'
),
(
    'cms_art_004',
    '双桶对象存储实战：MinIO 私有签名代理与公开桶只读缓存',
    'minio-dual-bucket-storage-guide',
    'cms_cat_docs',
    '运维团队',
    '详解如何在不暴露 MinIO 9000 端口的前提下，兼顾后台附件安全访问与 CMS 静态页面永久图片加载。',
    '<h2>为什么需要双桶策略</h2><p>企业内网与生产部署中，直接将 MinIO API 端口暴露在公网存在显著安全风险。FlexBoot4 采用<strong>私有桶 HMAC 代理 + 可选公开桶只读反代</strong>的双桶方案：</p><ul><li><strong>私有桶（flexboot4-files）</strong>：所有敏感业务文件默认走后端短期签名接口 <code>/api/admin/file/access/{token}/preview.{ext}</code> 流式传输。</li><li><strong>公开桶（flexboot4-public）</strong>：头像与 <code>cms</code> 业务类型图片可配置写入公开桶，经 Nginx <code>/public-files/</code>（仅放行 GET/HEAD）返回永久可缓存地址。</li><li><strong>静态站点自包含导出</strong>：当处于纯本地存储模式或需要打离线 ZIP 包时，CMS 发布引擎会自动将所需图片与附件拷贝进静态站点目录，保证脱机环境依然可用。</li></ul>',
    164, 19, 'PUBLISHED', now() - interval '4 days', '1', now() - interval '4 days', '文档完整，可发布',
    FALSE, FALSE, '官方部署文档', 'MinIO,对象存储,双桶策略,Nginx,CMS', '详解 FlexBoot4 双桶对象存储配置与 CMS 离线静态媒体导出机制。', 4,
    '1', '1', now() - interval '5 days', now() - interval '4 days', '示例文章04'
),
(
    'cms_art_005',
    '某省政务一体化门户：零外网环境下的离线 CMS 静态化改造案例',
    'government-portal-offline-cms-case',
    'cms_cat_cases',
    '解决方案部',
    '依托 FlexBoot4 离线图标体系、本地富文本与静态建站能力，在严格物理隔离政务网中实现安全高效的门户运营。',
    '<h2>项目背景与挑战</h2><p>某省级政务信息平台运行在严格物理隔离的电子政务外网中，严禁任何公网 CDN 脚本、字体与外部图床回源请求，同时要求门户首页与政策公告页面能够承受突发高频并发访问。</p><h3>落地方案</h3><ol><li><strong>纯离线管理后台</strong>：管理端所有图标、样式、富文本编辑器与模板工作台 100% 本地打包，无任何外网请求。</li><li><strong>编辑审核与静态分离</strong>：采编人员在内网管理台完成稿件撰写、合规脱敏与领导审批后，一键生成全站静态 HTML。</li><li><strong>Nginx 极速托管</strong>：静态产出直接由前端 Nginx 托管与 gzip 压缩，并发承载能力提升 20 倍以上且彻底隔离后台数据库。</li></ol><blockquote><p>上线后累计稳定发布栏目 24 个、政策文件 1,200 余篇，整站响应时间稳定在 15ms 以内。</p></blockquote>',
    215, 28, 'PUBLISHED', now() - interval '5 days', '1', now() - interval '5 days', '案例详实',
    FALSE, TRUE, '客户成功部', '政务门户,物理隔离,离线部署,静态网站案例', '分享某省级政务门户使用 FlexBoot4 实现离线静态化发布的实战经验。', 5,
    '1', '1', now() - interval '6 days', now() - interval '5 days', '示例文章05'
),
(
    'cms_art_006',
    '2026 企业内容中台趋势：静态优先架构（SSG）为何重回主流',
    'enterprise-cms-ssg-trend-2026',
    'cms_cat_news_industry',
    '行业观察员',
    '在安全合规与极速体验的双重诉求下，采用“动态后台管理 + 静态站点交付”正在成为企业官网与文档站的标准范式。',
    '<h2>从动态耦合到动静分离</h2><p>传统动态 CMS 每次页面访问都需要实时查询数据库并拼接模板，既面临 SQL 注入、后台暴露等安全风险，又需要为突发流量堆砌昂贵的应用集群。</p><p>现代<strong>动静分离（Headless / SSG）</strong>模式通过把管理端保留在内网安全区、仅对外发布静态 HTML/CSS/JS 与 JSON 索引，在安全性、首屏加载速度与运维成本上取得了完美平衡。</p><ul><li>零数据库运行时依赖，天然免疫常见 Web 漏洞；</li><li>支持 Git / ZIP / Nginx / 对象存储多通道极速分发；</li><li>结合客户端静态 JSON 索引，依然拥有即时站内搜索体验。</li></ul>',
    142, 16, 'PUBLISHED', now() - interval '6 days', '1', now() - interval '6 days', '同意发布',
    FALSE, FALSE, '行业研究观察', 'SSG,静态网站,内容中台,动静分离', '探讨企业门户从传统动态渲染向静态优先架构演进的核心驱动力。', 6,
    '1', '1', now() - interval '7 days', now() - interval '6 days', '示例文章06'
),
(
    'cms_art_007',
    '使用 Tiptap 富文本与内容安全清洗打造规范化排版体验',
    'tiptap-editor-and-jsoup-sanitizer',
    'cms_cat_tech_fe',
    '前端组 · 陈语墨',
    '介绍如何在 Vue 3 业务模块中接入 VbenTiptap 编辑器，并在服务端通过 Jsoup 白名单与脱敏管道守住内容安全底线。',
    '<h2>所见即所得与源码双模式</h2><p>在 FlexBoot4 CMS 中，我们直接复用底座内置的 <code>VbenTiptap</code> 组件，为采编人员提供标题层级、列表、高亮、引用、代码块与图片上传（支持本地选择、拖拽与粘贴上传）的完整写作体验，同时保留 HTML 源码切换以应对高级排版。</p><h3>服务端双重内容护栏</h3><ol><li><strong>Jsoup XSS 白名单过滤</strong>：保留合法排版标签与相对路径图片地址（<code>preserveRelativeLinks</code>），自动剔除潜在危险脚本与事件属性。</li><li><strong>敏感信息自动脱敏</strong>：在正文与摘要入库前自动识别并掩码个人手机号、邮箱与身份证号，降低内容合规风险（代码块内技术示例不受影响）。</li></ol>',
    173, 21, 'PUBLISHED', now() - interval '7 days', '1', now() - interval '7 days', '审核通过',
    FALSE, FALSE, '前端工程专栏', 'Tiptap,富文本,Jsoup,XSS防护,内容脱敏', '了解 FlexBoot4 CMS 前后端协同的富文本编辑与安全清洗机制。', 7,
    '1', '1', now() - interval '8 days', now() - interval '7 days', '示例文章07'
),
(
    'cms_art_008',
    '关于 FlexBoot4 —— 模块化全栈开发与内容发布底座',
    'about-flexboot4',
    'cms_cat_about',
    'FlexBoot4 团队',
    'FlexBoot4 致力于为开发者与企业团队提供开箱即用、架构清晰、完全支持离线交付的全栈开发基座。',
    '<h2>我们的理念</h2><p>FlexBoot4 基于 <strong>Java 25 + Spring Boot 4.2 + MyBatis-Flex + PostgreSQL</strong> 与 <strong>Vue 3 + TypeScript + Ant Design Vue</strong> 构建，追求代码可维护性、模块边界清晰度与离线交付可靠性。</p><h3>核心特色</h3><ul><li><strong>开箱即用的系统底座</strong>：完整覆盖 RBAC 权限、多因素认证（MFA）、动态菜单、操作日志分表、文件双桶存储与健康监控。</li><li><strong>可插拔业务生态</strong>：通过独立 Starter 与伴生前端包扩展 CMS 内容建站、SMS4J 多通道短信与流媒体能力。</li><li><strong>面向生产与离线交付</strong>：一套 <code>FLEXBOOT4_MODULES</code> 环境变量贯穿 Gradle、Flyway、Vite 与 Docker Compose。</li></ul><blockquote><p>欢迎在管理后台自由调整栏目、编辑文章与模板，亲身体验从内容生产到静态网站发布的全流程。</p></blockquote>',
    310, 45, 'PUBLISHED', now() - interval '8 days', '1', now() - interval '8 days', '关于我们单页上线',
    FALSE, FALSE, '官方介绍', '关于我们,FlexBoot4,全栈基座,团队愿景', '认识 FlexBoot4 全栈开发与静态内容发布底座的技术架构与核心理念。', 1,
    '1', '1', now() - interval '9 days', now() - interval '8 days', '单页栏目正文'
),
(
    'cms_art_009',
    '【待审示例】FlexBoot4 Docker Compose 生产环境调优清单',
    'docker-compose-production-tuning',
    'cms_cat_docs',
    '运维团队',
    '涵盖 PostgreSQL 连接池、Redis AOF 持久化、JVM 参数与 Nginx 静态缓存的生产调优建议（待审核状态演示）。',
    '<h2>生产调优建议</h2><p>在 Docker Compose 生产环境中部署 FlexBoot4 时，建议根据主机内存调整以下参数：</p><ul><li><code>JAVA_OPTS=-Xms512m -Xmx2048m</code></li><li>为 <code>/static/cms-pages/</code> 与 <code>/public-files/</code> 配置合理的浏览器缓存策略。</li><li>定期轮转或归档历史 ZIP 发布包以控制磁盘占用。</li></ul>',
    0, 0, 'PENDING', NULL, NULL, NULL, NULL,
    FALSE, FALSE, '内部投递', 'Docker,生产调优,运维指南', 'Docker Compose 生产环境部署与调优建议清单。', 8,
    '1', '1', now() - interval '12 hours', now() - interval '12 hours', '待审核演示文章01'
),
(
    'cms_art_010',
    '【待审示例】智慧园区综合门户升级项目实践总结',
    'smart-park-portal-upgrade-case',
    'cms_cat_cases',
    '解决方案部',
    '记录某大型高新产业园利用 FlexBoot4 CMS 统一管理多级园区公告、政策附件与活动专题页的过程（待审核演示）。',
    '<h2>项目成效</h2><p>通过将原有的 4 套分散网站整合至 FlexBoot4 CMS 平台，园区运营人员只需在一个后台完成内容审核，即可自动刷新静态门户与搜索索引。</p><ul><li>审核流程规范化，杜绝未经审批的内容直接上线；</li><li>附件下载统一纳管，所有政策 PDF 与表格模板随静态站同步分发。</li></ul>',
    0, 0, 'PENDING', NULL, NULL, NULL, NULL,
    FALSE, FALSE, '项目交付部', '智慧园区,门户整合,案例总结', '智慧园区门户升级项目实践总结。', 9,
    '1', '1', now() - interval '6 hours', now() - interval '6 hours', '待审核演示文章02'
),
(
    'cms_art_011',
    '【草稿示例】自定义站点主题模板开发规范（编写中）',
    'custom-theme-template-guide',
    'cms_cat_tech_arch',
    'FlexBoot4 核心团队',
    '面向模板开发者介绍 Thymeleaf 主题上下文变量、相对路径工具与静态搜索索引格式（草稿演示）。',
    '<h2>模板上下文变量说明</h2><p>本文档正在整理站点主题模板中可用的变量列表（<code>site</code>、<code>navCategories</code>、<code>articles</code>、<code>basePath</code> 等），欢迎完善后提交审核。</p>',
    0, 0, 'DRAFT', NULL, NULL, NULL, NULL,
    FALSE, FALSE, '内部草稿', '模板开发,Thymeleaf,主题规范', '自定义 CMS 静态网站主题模板开发说明草稿。', 10,
    '1', '1', now() - interval '3 hours', now() - interval '3 hours', '草稿演示文章'
),
(
    'cms_art_012',
    '【驳回示例】2026 年度系统集成服务能力白皮书摘要',
    'system-integration-whitepaper-2026',
    'cms_cat_news_company',
    '市场部',
    '系统集成能力与服务流程简介（被驳回状态演示，可修改后重新提交审核）。',
    '<h2>服务范围</h2><p>提供从底层基础设施规划、应用平台建设到全栈运维保障的一体化服务。</p>',
    0, 0, 'REJECTED', NULL, '1', now() - interval '5 hours', '请补充架构示意图与典型交付周期说明后重新提交审核。',
    FALSE, FALSE, '市场部投稿', '白皮书,系统集成', '驳回状态流程演示文章。', 11,
    '1', '1', now() - interval '1 day', now() - interval '5 hours', '驳回演示文章'
)
ON CONFLICT (id) DO NOTHING;

-- 5. 演示文章与标签关联
INSERT INTO cms_article_tag (id, article_id, tag_id, create_by, last_modify_by)
VALUES
('cms_at_001', 'cms_art_001', 'cms_tag_ssg', '1', '1'),
('cms_at_002', 'cms_art_001', 'cms_tag_release', '1', '1'),
('cms_at_003', 'cms_art_001', 'cms_tag_sb4', '1', '1'),
('cms_at_004', 'cms_art_002', 'cms_tag_java25', '1', '1'),
('cms_at_005', 'cms_art_002', 'cms_tag_sb4', '1', '1'),
('cms_at_006', 'cms_art_002', 'cms_tag_arch', '1', '1'),
('cms_at_007', 'cms_art_003', 'cms_tag_vue3', '1', '1'),
('cms_at_008', 'cms_art_003', 'cms_tag_arch', '1', '1'),
('cms_at_009', 'cms_art_003', 'cms_tag_practice', '1', '1'),
('cms_at_010', 'cms_art_004', 'cms_tag_cloud', '1', '1'),
('cms_at_011', 'cms_art_004', 'cms_tag_practice', '1', '1'),
('cms_at_012', 'cms_art_004', 'cms_tag_ssg', '1', '1'),
('cms_at_013', 'cms_art_005', 'cms_tag_ssg', '1', '1'),
('cms_at_014', 'cms_art_005', 'cms_tag_cloud', '1', '1'),
('cms_at_015', 'cms_art_005', 'cms_tag_practice', '1', '1'),
('cms_at_016', 'cms_art_006', 'cms_tag_ssg', '1', '1'),
('cms_at_017', 'cms_art_006', 'cms_tag_arch', '1', '1'),
('cms_at_018', 'cms_art_007', 'cms_tag_vue3', '1', '1'),
('cms_at_019', 'cms_art_007', 'cms_tag_practice', '1', '1'),
('cms_at_020', 'cms_art_008', 'cms_tag_java25', '1', '1'),
('cms_at_021', 'cms_art_008', 'cms_tag_sb4', '1', '1'),
('cms_at_022', 'cms_art_008', 'cms_tag_vue3', '1', '1'),
('cms_at_023', 'cms_art_009', 'cms_tag_cloud', '1', '1'),
('cms_at_024', 'cms_art_010', 'cms_tag_ssg', '1', '1'),
('cms_at_025', 'cms_art_011', 'cms_tag_ssg', '1', '1'),
('cms_at_026', 'cms_art_012', 'cms_tag_practice', '1', '1')
ON CONFLICT (id) DO NOTHING;

-- 同步刷新标签 use_count（确保非 0 且与关联数据一致）
UPDATE cms_tag t
SET use_count = COALESCE((
    SELECT COUNT(*)
    FROM cms_article_tag atg
    INNER JOIN cms_article a ON a.id = atg.article_id AND a.del_flag = 0
    WHERE atg.tag_id = t.id AND atg.del_flag = 0
), 0)
WHERE t.del_flag = 0;
