/*-
 * #%L
 * BroadleafCommerce Framework Web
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
package org.broadleafcommerce.core.web.service;

import org.broadleafcommerce.common.security.service.ExploitProtectionService;
import org.broadleafcommerce.core.search.domain.SearchCriteria;
import org.junit.Assert;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Verifies that the Solr request handler supplied through the "qt" request parameter is validated before it
 * reaches {@link SearchCriteria}. Without validation an attacker can select an arbitrary Solr handler (e.g.
 * "/admin/luke") or escape the catalog core entirely ("/../admin/cores", "/../customers/select") and reach
 * Solr's admin API or other cores. See Help Scout #59208.
 */
public class SearchFacetDTOServiceImplRequestHandlerTest {

    private SearchFacetDTOServiceImpl service(final Set<String> allowedHandlers) {
        SearchFacetDTOServiceImpl service = new SearchFacetDTOServiceImpl() {
            @Override
            protected int getDefaultPageSize() {
                return 15;
            }

            @Override
            protected int getMaxPageSize() {
                return 100;
            }

            @Override
            protected Set<String> getAllowedRequestHandlers() {
                return allowedHandlers;
            }
        };
        service.exploitProtectionService = (ExploitProtectionService) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {ExploitProtectionService.class},
                (p, m, a) -> "cleanString".equals(m.getName()) ? a[0] : null);
        return service;
    }

    private HttpServletRequest request(String q, String qt) {
        Map<String, String[]> params = new LinkedHashMap<>();
        params.put("q", new String[] {q});
        params.put("qt", new String[] {qt});
        return (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {HttpServletRequest.class},
                (p, m, a) -> {
                    switch (m.getName()) {
                        case "getParameterMap": return params;
                        case "getParameter": return params.containsKey(a[0]) ? params.get(a[0])[0] : null;
                        default: return null;
                    }
                });
    }

    private String resolvedHandler(Set<String> allowedHandlers, String qt) {
        return service(allowedHandlers).buildSearchCriteria(request("shirt", qt)).getRequestHandler();
    }

    private void assertRejected(Set<String> allowedHandlers, String qt) {
        String handler = resolvedHandler(allowedHandlers, qt);
        Assert.assertNull("qt=" + qt + " must not reach Solr, but requestHandler=" + handler, handler);
    }

    // A realistic allow-list (the storefront's own search handler is permitted) must still refuse every
    // handler the attacker would want.

    @Test
    public void adminLukeHandlerIsRejected() {
        assertRejected(Set.of("/select"), "/admin/luke");
    }

    @Test
    public void adminSystemHandlerWithoutSlashIsRejected() {
        assertRejected(Set.of("/select"), "admin/system");
    }

    @Test
    public void pathTraversalToCoreAdminIsRejected() {
        assertRejected(Set.of("/select"), "/../admin/cores?action=STATUS&x=");
    }

    @Test
    public void pathTraversalToOtherCoreIsRejected() {
        assertRejected(Set.of("/select"), "/../customers/select?x=");
    }

    @Test
    public void updateHandlerIsRejected() {
        assertRejected(Set.of("/select"), "/update?commit=true&x=");
    }

    // By default nothing is allowed, so even an otherwise-plausible handler name is ignored.

    @Test
    public void nothingIsAllowedByDefault() {
        assertRejected(Set.of(), "/select");
    }

    // A handler that is explicitly permitted and syntactically safe is honored.

    @Test
    public void permittedHandlerIsHonored() {
        Assert.assertEquals("/select", resolvedHandler(Set.of("/select"), "/select"));
    }

    @Test
    public void permittedHandlerWithoutLeadingSlashIsHonoredAndNormalized() {
        Assert.assertEquals("/select", resolvedHandler(Set.of("/select"), "select"));
    }

    // The syntactic guard wins over the allow-list: a traversal value can never be honored even if someone
    // mistakenly lists it as permitted.

    @Test
    public void unsafeValueIsRejectedEvenIfListed() {
        assertRejected(Set.of("/../admin/cores"), "/../admin/cores");
    }
}
