-- CMS 模块增量升级：站点配置表、文章/栏目/发布记录字段增强、逻辑删除唯一索引修正、状态字典与新菜单权限

CREATE TABLE IF NOT EXISTS cms_site (
    id VARCHAR(64) PRIMARY KEY,
    site_name VARCHAR(200) NOT NULL,
    site_subtitle VARCHAR(300),
    site_url VARCHAR(500),
    logo_file_id VARCHAR(64),
    favicon_file_id VARCHAR(64),
    seo_keywords VARCHAR(500),
    seo_description TEXT,
    copyright VARCHAR(300),
    icp_number VARCHAR(120),
    theme_color VARCHAR(32) DEFAULT '#2563eb',
    page_size INTEGER DEFAULT 9,
    hero_title VARCHAR(300),
    hero_subtitle TEXT,
    hero_cta_text VARCHAR(100),
    hero_cta_url VARCHAR(300),
    footer_links_json TEXT,
    auto_publish_site_on_approve BOOLEAN DEFAULT TRUE,
    status INTEGER DEFAULT 1,
    version BIGINT DEFAULT 0,
    del_flag INTEGER DEFAULT 0,
    create_time TIMESTAMP DEFAULT now(),
    last_modify_time TIMESTAMP DEFAULT now(),
    create_by VARCHAR(64),
    last_modify_by VARCHAR(64),
    remark TEXT,
    CONSTRAINT fk_cms_site_logo FOREIGN KEY (logo_file_id) REFERENCES sys_file(id) ON DELETE SET NULL,
    CONSTRAINT fk_cms_site_favicon FOREIGN KEY (favicon_file_id) REFERENCES sys_file(id) ON DELETE SET NULL
);

COMMENT ON TABLE cms_site IS 'CMS 站点配置表';
COMMENT ON COLUMN cms_site.id IS '主键ID';
COMMENT ON COLUMN cms_site.site_name IS '站点名称';
COMMENT ON COLUMN cms_site.site_subtitle IS '站点副标题';
COMMENT ON COLUMN cms_site.site_url IS '站点对外访问地址（可选）';
COMMENT ON COLUMN cms_site.logo_file_id IS '站点 Logo 文件ID，关联 sys_file.id';
COMMENT ON COLUMN cms_site.favicon_file_id IS '站点 Favicon 文件ID，关联 sys_file.id';
COMMENT ON COLUMN cms_site.seo_keywords IS 'SEO 关键词';
COMMENT ON COLUMN cms_site.seo_description IS 'SEO 描述';
COMMENT ON COLUMN cms_site.copyright IS '页脚版权信息';
COMMENT ON COLUMN cms_site.icp_number IS 'ICP 备案号';
COMMENT ON COLUMN cms_site.theme_color IS '主题主色调（十六进制）';
COMMENT ON COLUMN cms_site.page_size IS '静态分页每页文章数';
COMMENT ON COLUMN cms_site.hero_title IS '首页 Hero 大标题';
COMMENT ON COLUMN cms_site.hero_subtitle IS '首页 Hero 副标题';
COMMENT ON COLUMN cms_site.hero_cta_text IS '首页 Hero 行动按钮文案';
COMMENT ON COLUMN cms_site.hero_cta_url IS '首页 Hero 行动按钮链接';
COMMENT ON COLUMN cms_site.footer_links_json IS '页脚快捷链接分组 JSON';
COMMENT ON COLUMN cms_site.auto_publish_site_on_approve IS '文章审核通过/发布/下线时是否自动重发布静态站点';
COMMENT ON COLUMN cms_site.status IS '站点状态：0-维护，1-启用';

-- 栏目表字段增强与存活唯一索引
ALTER TABLE cms_category ADD COLUMN IF NOT EXISTS show_in_nav BOOLEAN DEFAULT TRUE;
ALTER TABLE cms_category ADD COLUMN IF NOT EXISTS template_name VARCHAR(100) DEFAULT 'category.html';
COMMENT ON COLUMN cms_category.show_in_nav IS '是否显示在站点顶部导航';
COMMENT ON COLUMN cms_category.template_name IS '栏目静态模板名：category.html / page.html';

CREATE UNIQUE INDEX IF NOT EXISTS uk_cms_category_code_alive
    ON cms_category(category_code)
    WHERE del_flag = 0 AND category_code IS NOT NULL AND btrim(category_code) <> '';

-- 文章表字段增强与存活唯一索引
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS slug VARCHAR(200);
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS is_top BOOLEAN DEFAULT FALSE;
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS is_recommend BOOLEAN DEFAULT FALSE;
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS source VARCHAR(200);
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS seo_keywords VARCHAR(500);
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS seo_description VARCHAR(500);
ALTER TABLE cms_article ADD COLUMN IF NOT EXISTS static_url VARCHAR(500);

COMMENT ON COLUMN cms_article.slug IS '自定义静态页路径别名（不含后缀）';
COMMENT ON COLUMN cms_article.is_top IS '是否置顶';
COMMENT ON COLUMN cms_article.is_recommend IS '是否精选推荐';
COMMENT ON COLUMN cms_article.source IS '文章来源';
COMMENT ON COLUMN cms_article.seo_keywords IS '文章 SEO 关键词';
COMMENT ON COLUMN cms_article.seo_description IS '文章 SEO 描述';
COMMENT ON COLUMN cms_article.static_url IS '最近一次静态站点发布后的相对 URL';

CREATE UNIQUE INDEX IF NOT EXISTS uk_cms_article_slug_alive
    ON cms_article(slug)
    WHERE del_flag = 0 AND slug IS NOT NULL AND btrim(slug) <> '';

-- 修正标签与文章标签关联表在逻辑删除下的唯一约束，避免软删除后无法重建同名标签或重绑标签
ALTER TABLE cms_tag DROP CONSTRAINT IF EXISTS cms_tag_tag_name_key;
CREATE UNIQUE INDEX IF NOT EXISTS uk_cms_tag_tag_name_alive
    ON cms_tag(tag_name)
    WHERE del_flag = 0;

ALTER TABLE cms_article_tag DROP CONSTRAINT IF EXISTS uk_cms_article_tag_article_tag;
CREATE UNIQUE INDEX IF NOT EXISTS uk_cms_article_tag_article_tag_alive
    ON cms_article_tag(article_id, tag_id)
    WHERE del_flag = 0;

-- 发布记录表扩展统计字段
ALTER TABLE cms_template_publish_record ADD COLUMN IF NOT EXISTS publish_mode VARCHAR(32) DEFAULT 'SITE_BUILD';
ALTER TABLE cms_template_publish_record ADD COLUMN IF NOT EXISTS article_count INTEGER DEFAULT 0;
ALTER TABLE cms_template_publish_record ADD COLUMN IF NOT EXISTS category_count INTEGER DEFAULT 0;
ALTER TABLE cms_template_publish_record ADD COLUMN IF NOT EXISTS duration_ms BIGINT DEFAULT 0;

COMMENT ON COLUMN cms_template_publish_record.publish_mode IS '发布模式：SITE_BUILD / TEMPLATE_COPY';
COMMENT ON COLUMN cms_template_publish_record.article_count IS '发布的已上线文章数';
COMMENT ON COLUMN cms_template_publish_record.category_count IS '发布的启用栏目数';
COMMENT ON COLUMN cms_template_publish_record.duration_ms IS '发布耗时（毫秒）';

-- 初始化 CMS 文章状态系统字典（修复 CmsArticle.statusStr 字典解析）
INSERT INTO sys_dict_type (id, code, name, status, order_no, create_time, last_modify_time, del_flag, version, remark)
VALUES ('dict_cms_article_status', 'cms_article_status', 'CMS文章状态', 1, 20, now(), now(), 0, 0, 'CMS文章发布生命周期状态')
ON CONFLICT (id) DO UPDATE SET
    code = EXCLUDED.code,
    name = EXCLUDED.name,
    status = EXCLUDED.status,
    order_no = EXCLUDED.order_no,
    last_modify_time = now();

INSERT INTO sys_dict_item (id, type_id, item_code, item_text, item_value, status, order_no,
                           create_time, last_modify_time, del_flag, version)
VALUES
('dict_cms_article_status_draft', 'dict_cms_article_status', 'draft', '草稿', 'DRAFT', 1, 1, now(), now(), 0, 0),
('dict_cms_article_status_pending', 'dict_cms_article_status', 'pending', '待审核', 'PENDING', 1, 2, now(), now(), 0, 0),
('dict_cms_article_status_published', 'dict_cms_article_status', 'published', '已发布', 'PUBLISHED', 1, 3, now(), now(), 0, 0),
('dict_cms_article_status_rejected', 'dict_cms_article_status', 'rejected', '已驳回', 'REJECTED', 1, 4, now(), now(), 0, 0),
('dict_cms_article_status_offline', 'dict_cms_article_status', 'offline', '已下线', 'OFFLINE', 1, 5, now(), now(), 0, 0)
ON CONFLICT (id) DO UPDATE SET
    type_id = EXCLUDED.type_id,
    item_code = EXCLUDED.item_code,
    item_text = EXCLUDED.item_text,
    item_value = EXCLUDED.item_value,
    status = EXCLUDED.status,
    order_no = EXCLUDED.order_no,
    last_modify_time = now();

-- 增量菜单与按钮权限：站点设置与发布、文章直发/下线、模板新建/重置
INSERT INTO sys_menu (id, parent_id, path, name, component, title, icon, order_no,
                      hide_in_menu, keep_alive, type, auth_code, status,
                      create_time, last_modify_time, del_flag, version)
VALUES
('cms_menu_site', 'cms_menu_root', '/cms/site', 'CmsSite', '/cms/site/index',
 'cms.site.title', 'ant-design:global-outlined', 0,
 false, true, 'menu', 'cms:site:view', 1,
 now(), now(), 0, 0)
ON CONFLICT (id) DO UPDATE SET
    parent_id = EXCLUDED.parent_id,
    path = EXCLUDED.path,
    name = EXCLUDED.name,
    component = EXCLUDED.component,
    title = EXCLUDED.title,
    icon = EXCLUDED.icon,
    order_no = EXCLUDED.order_no,
    hide_in_menu = EXCLUDED.hide_in_menu,
    keep_alive = EXCLUDED.keep_alive,
    type = EXCLUDED.type,
    auth_code = EXCLUDED.auth_code,
    status = EXCLUDED.status,
    last_modify_time = now();

INSERT INTO sys_menu (id, parent_id, path, name, component, title, icon, order_no,
                      hide_in_menu, keep_alive, type, auth_code, status,
                      create_time, last_modify_time, del_flag, version)
VALUES
('cms_site_edit_btn', 'cms_menu_site', '', 'CmsSiteEdit', '', 'cms.site.save', '', 10, true, false, 'button', 'cms:site:edit', 1, now(), now(), 0, 0),
('cms_site_publish_btn', 'cms_menu_site', '', 'CmsSitePublish', '', 'cms.site.publish', '', 20, true, false, 'button', 'cms:site:publish', 1, now(), now(), 0, 0),
('cms_menu_article_publish_btn', 'cms_menu_article', '', 'CmsArticlePublish', '', 'cms.article.publishAction', '', 98, true, false, 'button', 'cms:article:publish', 1, now(), now(), 0, 0),
('cms_menu_template_create_btn', 'cms_menu_template', '', 'CmsTemplateCreate', '', 'cms.template.createAction', '', 96, true, false, 'button', 'cms:template:create', 1, now(), now(), 0, 0),
('cms_menu_template_reset_btn', 'cms_menu_template', '', 'CmsTemplateReset', '', 'cms.template.resetAction', '', 97, true, false, 'button', 'cms:template:reset', 1, now(), now(), 0, 0)
ON CONFLICT (id) DO UPDATE SET
    parent_id = EXCLUDED.parent_id,
    path = '',
    name = EXCLUDED.name,
    component = '',
    title = EXCLUDED.title,
    icon = EXCLUDED.icon,
    order_no = EXCLUDED.order_no,
    hide_in_menu = true,
    keep_alive = false,
    type = 'button',
    auth_code = EXCLUDED.auth_code,
    status = EXCLUDED.status,
    last_modify_time = now();
