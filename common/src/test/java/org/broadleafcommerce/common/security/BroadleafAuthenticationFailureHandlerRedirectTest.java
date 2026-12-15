/*-
 * #%L
 * BroadleafCommerce Common Libraries
 * %%
 * Copyright (C) 2009 - 2026 Broadleaf Commerce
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
package org.broadleafcommerce.common.security;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;

/**
 * QA#5532: failureUrl/successUrl on a failed login must stay on the site.
 */
public class BroadleafAuthenticationFailureHandlerRedirectTest {

    private String failLogin(String failureUrl, String successUrl) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login_post.htm");
        if (failureUrl != null) {
            request.setParameter("failureUrl", failureUrl);
        }
        if (successUrl != null) {
            request.setParameter("successUrl", successUrl);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        new BroadleafAuthenticationFailureHandler("/login?error=true")
                .onAuthenticationFailure(request, response, new BadCredentialsException("bad"));
        return response.getRedirectedUrl();
    }

    @Test
    public void testOffSiteFailureUrlFallsBackToDefault() throws Exception {
        for (String url : new String[]{"//2130706433", "//0x7f000001", "//localhost:9999", "//evil.example",
                "/\\evil", "https://evil.example"}) {
            Assert.assertEquals(url, "/login?error=true", failLogin(url, null));
        }
    }

    @Test
    public void testOffSiteSuccessUrlIsDropped() throws Exception {
        Assert.assertEquals("/login?error=true", failLogin(null, "//evil.example"));
    }

    @Test
    public void testLocalUrlsAreKept() throws Exception {
        Assert.assertEquals("/checkout/login?error=1", failLogin("/checkout/login?error=1", null));
        Assert.assertEquals("/login?error=true&successUrl=/account", failLogin(null, "/account"));
    }

}
