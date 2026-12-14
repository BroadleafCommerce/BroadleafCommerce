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

import org.apache.solr.client.solrj.SolrClient;
import org.apache.solr.common.SolrDocument;
import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.broadleafcommerce.core.search.service.solr.DelegatingHttpSolrClient;
import org.springframework.test.context.ContextConfiguration;
import org.testng.annotations.Test;

import jakarta.annotation.Resource;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotNull;
import static org.testng.Assert.assertNull;

/**
 * Catalog indexing and search against a standalone Solr, where a reindex swaps the primary and reindex cores.
 */
@ContextConfiguration(classes = SolrStandaloneTestConfiguration.class)
public class SolrStandaloneSearchIT extends AbstractSolrSearchIT {

    protected static final String TEST_DOCUMENT_ID = "delegating-client-test";

    @Resource
    protected SolrTestServer solrTestServer;

    @Override
    protected String primaryTarget() throws Exception {
        return solrTestServer.coreInstanceDir(SolrTestServer.PRIMARY_CORE);
    }

    @Override
    protected boolean supportsCommandHandler() {
        return false;
    }

    @Test(priority = 100)
    public void delegatingHttpSolrClient() throws Exception {
        ensureIndexed();
        String baseUrl = solrTestServer.getBaseUrl();
        long primaryCount = count(SolrTestClients.http(baseUrl + "/" + SolrTestServer.PRIMARY_CORE), null);
        long reindexCount = count(SolrTestClients.http(baseUrl + "/" + SolrTestServer.REINDEX_CORE), null);

        try (DelegatingHttpSolrClient client = new DelegatingHttpSolrClient(SolrTestClients.http(baseUrl),
                SolrTestServer.PRIMARY_CORE)) {
            assertEquals(count(client, null), primaryCount, "Default collection");
            assertEquals(count(client, SolrTestServer.PRIMARY_CORE), primaryCount, "Explicit primary collection");
            assertEquals(count(client, SolrTestServer.REINDEX_CORE), reindexCount, "Explicit reindex collection");

            SolrInputDocument document = new SolrInputDocument();
            document.setField("id", TEST_DOCUMENT_ID);
            document.setField("name_s", "Delegating client test");
            client.add(document);
            client.commit();
            SolrDocument stored = client.getById(TEST_DOCUMENT_ID);
            assertNotNull(stored);
            assertEquals(stored.getFieldValue("name_s"), "Delegating client test");
            assertEquals(count(client, null), primaryCount + 1);

            client.deleteById(TEST_DOCUMENT_ID);
            client.commit();
            assertNull(client.getById(TEST_DOCUMENT_ID));
            assertEquals(count(client, null), primaryCount);
        }
    }

    protected long count(SolrClient client, String collection) throws Exception {
        ModifiableSolrParams params = new ModifiableSolrParams().set("q", "*:*").set("rows", 0);
        return (collection == null ? client.query(params) : client.query(collection, params)).getResults().getNumFound();
    }
}
