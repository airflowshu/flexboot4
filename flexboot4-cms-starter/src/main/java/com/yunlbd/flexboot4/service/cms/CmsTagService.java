package com.yunlbd.flexboot4.service.cms;

import com.yunlbd.flexboot4.entity.cms.CmsTag;
import com.yunlbd.flexboot4.service.sys.IExtendedService;

import java.util.Collection;

public interface CmsTagService extends IExtendedService<CmsTag> {

    void recalculateUseCount(String tagId);

    void recalculateUseCounts(Collection<String> tagIds);

    void recalculateAllUseCounts();
}
