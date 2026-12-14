/*-
 * #%L
 * BroadleafCommerce Integration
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
package org.broadleafcommerce.test.solr;

import org.apache.solr.client.solrj.impl.CloudSolrClient;
import org.apache.solr.client.solrj.impl.HttpSolrClient;

import java.util.List;
import java.util.Optional;

/**
 * Builds SolrJ clients the way a Broadleaf site configures them.
 */
public final class SolrTestClients {

    private SolrTestClients() {
    }

    public static HttpSolrClient http(String url) {
        return new HttpSolrClient.Builder(url).build();
    }

    public static CloudSolrClient cloud(String zkHost, String defaultCollection) {
        return new CloudSolrClient.Builder(List.of(zkHost), Optional.empty())
                .withDefaultCollection(defaultCollection)
                .build();
    }
}
