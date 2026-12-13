package com.yunlbd.flexboot4.security;

import java.util.List;

/**
 * Extension hook for business modules and starters to append public URL patterns
 * without overwriting the built-in framework whitelist.
 */
@FunctionalInterface
public interface SecurityIgnoreUrlsCustomizer {

    void customize(List<String> ignoreUrls);
}
