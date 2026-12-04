/*-
 * #%L
 * BroadleafCommerce Framework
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
package org.broadleafcommerce.core.search.service.solr;

import org.apache.solr.client.solrj.SolrQuery;
import org.junit.Assert;
import org.junit.Test;

/**
 * Verifies the defense-in-depth guard in {@link SolrSearchServiceImpl#applyRequestHandler}: regardless of how
 * the search criteria was populated, a request handler is only sent to Solr when it is a syntactically safe
 * handler path. This blocks path traversal and request-parameter injection through the Solr request path.
 * See Help Scout #59208.
 */
public class SolrSearchServiceRequestHandlerTest {

    private final SolrSearchServiceImpl service = new SolrSearchServiceImpl();

    private String applied(String requestHandler) {
        SolrQuery solrQuery = new SolrQuery();
        service.applyRequestHandler(solrQuery, requestHandler);
        return solrQuery.getRequestHandler();
    }

    @Test
    public void safeHandlerIsApplied() {
        Assert.assertEquals("/select", applied("/select"));
    }

    @Test
    public void blankHandlerIsLeftUnset() {
        Assert.assertNull(applied(null));
        Assert.assertNull(applied(""));
    }

    @Test
    public void pathTraversalIsRejected() {
        Assert.assertNull(applied("/../admin/cores?action=STATUS&x="));
    }

    @Test
    public void parameterInjectionIsRejected() {
        Assert.assertNull(applied("/update?commit=true&x="));
    }
}
