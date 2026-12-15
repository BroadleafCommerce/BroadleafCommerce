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
package org.broadleafcommerce.common.security;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.net.MalformedURLException;

/**
 * QA#5532: protocol-relative successUrl/failureUrl values must not bypass the local check.
 */
public class LocalRedirectStrategyTest {

    private MockHttpServletRequest request(String param, String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setServerName("test.localhost");
        request.setServerPort(8443);
        request.setScheme("https");
        request.setParameter(param, value);
        return request;
    }

    private String redirect(String param, String url) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        new LocalRedirectStrategy().sendRedirect(request(param, url), response, url);
        return response.getRedirectedUrl();
    }

    @Test
    public void testProtocolRelativeUrlsAreRejected() throws Exception {
        for (String url : new String[]{"//evil.example", "/\\evil.example", "/%2Fevil.example", "https://evil.example"}) {
            for (String param : new String[]{"successUrl", "failureUrl"}) {
                try {
                    redirect(param, url);
                    Assert.fail("expected " + param + "=" + url + " to be rejected");
                } catch (MalformedURLException expected) {
                    // expected
                }
            }
        }
    }

    @Test
    public void testLocalAndSameHostUrlsAreAllowed() throws Exception {
        Assert.assertEquals("/account", redirect("successUrl", "/account"));
        Assert.assertEquals("https://test.localhost/account", redirect("successUrl", "https://test.localhost/account"));
    }

    @Test
    public void testServerChosenUrlIsNotChecked() throws Exception {
        // not a request parameter value: the application chose it, so it is left alone as before
        MockHttpServletResponse response = new MockHttpServletResponse();
        new LocalRedirectStrategy().sendRedirect(request("successUrl", "/account"), response, "https://partner.example/");
        Assert.assertEquals("https://partner.example/", response.getRedirectedUrl());
    }

}
