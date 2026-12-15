-- CMS 多主题管理与静态站点主题切换扩展（幂等，严禁修改 V3000-V3030）

ALTER TABLE cms_site
    ADD COLUMN IF NOT EXISTS active_theme VARCHAR(64) NOT NULL DEFAULT 'default';
COMMENT ON COLUMN cms_site.active_theme IS '当前启用的静态站点主题编码';

UPDATE cms_site
SET active_theme = 'default'
WHERE active_theme IS NULL OR btrim(active_theme) = '';

ALTER TABLE cms_template_publish_record
    ADD COLUMN IF NOT EXISTS theme_code VARCHAR(64);
COMMENT ON COLUMN cms_template_publish_record.theme_code IS '本次发布使用的主题编码';
