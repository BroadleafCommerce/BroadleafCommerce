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

import org.broadleafcommerce.core.search.service.SearchService;
import org.broadleafcommerce.core.search.service.solr.SolrConfiguration;
import org.broadleafcommerce.core.search.service.solr.SolrSearchServiceImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the catalog search to a standalone Solr with separate primary and reindex cores.
 */
@Configuration
public class SolrStandaloneTestConfiguration {

    @Bean
    public SolrTestServer solrTestServer() throws Exception {
        return SolrTestServer.standalone();
    }

    @Bean
    public SolrConfiguration blCatalogSolrConfiguration(SolrTestServer server) {
        String url = server.getBaseUrl();
        return new SolrConfiguration(
                SolrTestClients.http(url + "/" + SolrTestServer.PRIMARY_CORE),
                SolrTestClients.http(url + "/" + SolrTestServer.REINDEX_CORE),
                SolrTestClients.http(url));
    }

    @Bean
    public SearchService blSearchService() {
        return new SolrSearchServiceImpl();
    }
}
