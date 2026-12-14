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
import org.apache.solr.client.solrj.request.CollectionAdminRequest;
import org.springframework.test.context.ContextConfiguration;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

import static org.testng.Assert.assertTrue;

/**
 * Catalog indexing and search against SolrCloud, starting from an empty cluster. Broadleaf creates the collections
 * and aliases, and a reindex swaps the aliases.
 */
@ContextConfiguration(classes = SolrCloudTestConfiguration.class)
public class SolrCloudSearchIT extends AbstractSolrSearchIT {

    @Test
    public void collectionsAndAliasesCreated() throws Exception {
        CloudSolrClient client = (CloudSolrClient) solrConfiguration.getServer();
        Map<String, String> aliases = aliases(client);
        assertTrue(aliases.containsKey(SolrTestServer.PRIMARY_CORE), "Aliases: " + aliases);
        assertTrue(aliases.containsKey(SolrTestServer.REINDEX_CORE), "Aliases: " + aliases);
        List<String> collections = CollectionAdminRequest.listCollections(client);
        assertTrue(collections.contains(aliases.get(SolrTestServer.PRIMARY_CORE)), "Collections: " + collections);
        assertTrue(collections.contains(aliases.get(SolrTestServer.REINDEX_CORE)), "Collections: " + collections);
    }

    @Override
    protected String primaryTarget() throws Exception {
        return aliases((CloudSolrClient) solrConfiguration.getServer()).get(SolrTestServer.PRIMARY_CORE);
    }

    protected Map<String, String> aliases(CloudSolrClient client) throws Exception {
        return new CollectionAdminRequest.ListAliases().process(client).getAliases();
    }
}
