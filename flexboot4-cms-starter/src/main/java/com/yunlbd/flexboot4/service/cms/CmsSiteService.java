package com.yunlbd.flexboot4.service.cms;

import com.yunlbd.flexboot4.dto.cms.CmsSiteUpdateReq;
import com.yunlbd.flexboot4.entity.cms.CmsSite;
import com.yunlbd.flexboot4.service.sys.IExtendedService;
import com.yunlbd.flexboot4.vo.cms.CmsSiteStatsVO;

public interface CmsSiteService extends IExtendedService<CmsSite> {

    String DEFAULT_SITE_ID = "cms_site_default";

    CmsSite getOrCreateDefaultSite();

    CmsSite updateSiteConfig(CmsSiteUpdateReq req);

    CmsSite updateActiveTheme(String themeCode);

    CmsSiteStatsVO getSiteStats();
}
