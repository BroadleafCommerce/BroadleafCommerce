/*-
 * #%L
 * BroadleafCommerce Common Libraries
 * %%
 * Copyright (C) 2009 - 2027 Broadleaf Commerce
 * %%
 * Licensed under the Broadleaf Fair Use License Agreement, Version 1.0
 * (the "Fair Use License" located  at http://license.broadleafcommerce.org/fair_use_license-1.0.txt)
 * unless the restrictions on use therein are violated and require payment to Broadleaf in which case
 * the Broadleaf End User License Agreement (EULA), Version 1.1
 * (the "Commercial License" located at http://license.broadleafcommerce.org/commercial_license-1.1.txt)
 * shall apply.
 * 
 * Alternatively, the Commercial License may be replaced with a mutually agreed upon license (the "Custom License")
 * between you and Broadleaf Commerce. You may not use this file except in compliance with the applicable license.
 * #L%
 */
package org.broadleafcommerce.common.util;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * QA#5532: redirect targets taken from the request must stay on the site.
 */
public class UrlUtilRedirectTest {

    @Test
    public void testLocalUrlsAreAllowed() {
        String[] local = {"/", "/account", "/account/orders?page=2", "/search?q=a:b&x=1#top", "/login.htm",
                "/cart%2Fitems", "account", "account/orders", "?error=true", "/a+b", "/caf%C3%A9"};
        for (String url : local) {
            Assert.assertTrue(url, UrlUtil.isLocalRedirectUrl(url));
        }
    }

    @Test
    public void testOffSiteUrlsAreRejected() {
        String[] offSite = {null, "", "//evil.example", "///evil.example", "/\\evil.example", "\\\\evil.example",
                "\\/evil.example", "/%2Fevil.example", "%2F%2Fevil.example", "/%5Cevil.example", "/%252Fevil.example",
                "https://evil.example", "http://evil.example", "HTTPS://evil.example", "javascript:alert(1)",
                "evil:foo/bar", " //evil.example", "/\t/evil.example", "/%09/evil.example", "/x%0d%0aSet-Cookie:a=b",
                "/%zz", "//2130706433", "//localhost:9999"};
        for (String url : offSite) {
            Assert.assertFalse(String.valueOf(url), UrlUtil.isLocalRedirectUrl(url));
        }
    }

    @Test
    public void testSameHostUrl() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("test.localhost");
        Assert.assertTrue(UrlUtil.isSameHostUrl("https://test.localhost:8444/admin/product", request));
        Assert.assertTrue(UrlUtil.isSameHostUrl("http://TEST.localhost/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("https://evil.example/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("https://test.localhost@evil.example/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("https://test.localhost.evil.example/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("//test.localhost/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("ftp://test.localhost/admin", request));
        Assert.assertFalse(UrlUtil.isSameHostUrl("/admin", request));
    }

}
