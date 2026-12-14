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

import org.apache.solr.common.SolrInputDocument;
import org.apache.solr.common.params.ModifiableSolrParams;
import org.broadleafcommerce.common.exception.ServiceException;
import org.broadleafcommerce.common.locale.service.LocaleService;
import org.broadleafcommerce.common.web.BroadleafRequestContext;
import org.broadleafcommerce.core.catalog.domain.Category;
import org.broadleafcommerce.core.catalog.domain.Product;
import org.broadleafcommerce.core.catalog.service.CatalogService;
import org.broadleafcommerce.core.search.domain.SearchCriteria;
import org.broadleafcommerce.core.search.domain.SearchFacetDTO;
import org.broadleafcommerce.core.search.domain.SearchFacetResultDTO;
import org.broadleafcommerce.core.search.domain.SearchResult;
import org.broadleafcommerce.core.search.dao.SolrIndexDao;
import org.broadleafcommerce.core.search.service.SearchService;
import org.broadleafcommerce.core.search.service.solr.SolrConfiguration;
import org.broadleafcommerce.core.search.service.solr.SolrSearchServiceImpl;
import org.broadleafcommerce.core.search.service.solr.index.SolrIndexCachedOperation;
import org.broadleafcommerce.core.search.service.solr.index.SolrIndexService;
import org.broadleafcommerce.core.search.service.solr.indexer.AbstractSolrIndexUpdateServiceImpl;
import org.broadleafcommerce.core.search.service.solr.indexer.IncrementalUpdateCommand;
import org.broadleafcommerce.core.search.service.solr.indexer.SolrIndexUpdateCommandHandler;
import org.broadleafcommerce.core.search.service.solr.indexer.SolrUpdateCommand;
import org.broadleafcommerce.test.solr.SolrTestCatalog.Spec;
import org.broadleafcommerce.test.TestNGSiteIntegrationSetup;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.ServletWebRequest;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.SkipException;
import org.testng.annotations.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import jakarta.annotation.Resource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertTrue;

/**
 * Indexes {@link SolrTestCatalog} into a real Solr server and verifies Broadleaf's catalog search against it.
 * Subclasses select standalone or SolrCloud mode through their Spring configuration.
 */
public abstract class AbstractSolrSearchIT extends TestNGSiteIntegrationSetup {

    static {
        SolrTestInstrumentation.install();
    }

    protected static final int PAGE_SIZE = 5;

    @Resource(name = "blSearchService")
    protected SearchService searchService;

    @Resource(name = "blSolrIndexService")
    protected SolrIndexService solrIndexService;

    @Resource(name = "blSolrIndexDao")
    protected SolrIndexDao solrIndexDao;

    @Resource(name = "blCatalogSolrUpdateCommandHandler")
    protected SolrIndexUpdateCommandHandler catalogCommandHandler;

    @Resource(name = "blCatalogSolrConfiguration")
    protected SolrConfiguration solrConfiguration;

    @Resource(name = "blCatalogService")
    protected CatalogService catalogService;

    @Resource(name = "blLocaleService")
    protected LocaleService localeService;

    @Resource(name = "blTransactionManager")
    protected PlatformTransactionManager transactionManager;

    @PersistenceContext(unitName = "blPU")
    protected EntityManager em;

    protected Map<String, Category> categories;

    /**
     * Identifies the core or collection currently serving queries, so that swaps can be detected.
     */
    protected abstract String primaryTarget() throws Exception;

    /**
     * Whether the queued indexer's command handler can write to this setup. It addresses the primary and reindex
     * collections by name, which standalone clients bound to a core URL cannot resolve.
     */
    protected boolean supportsCommandHandler() {
        return true;
    }

    @BeforeClass(dependsOnMethods = "springTestContextPrepareTestInstance")
    public void createCatalog() {
        categories = new TransactionTemplate(transactionManager)
                .execute(status -> SolrTestCatalog.create(em, catalogService));
        LOG.info("Created the test catalog: " + SolrTestCatalog.PRODUCTS.size() + " products in "
                + categories.size() + " categories");
    }

    @BeforeMethod
    public void setUpRequestContext() {
        BroadleafRequestContext context = new BroadleafRequestContext();
        context.setLocale(localeService.findDefaultLocale());
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        context.setRequest(request);
        context.setResponse(response);
        context.setWebRequest(new ServletWebRequest(request, response));
        BroadleafRequestContext.setBroadleafRequestContext(context);
    }

    @AfterMethod
    public void clearRequestContext() {
        BroadleafRequestContext.setBroadleafRequestContext(null);
    }

    @Test
    public void searchServiceIsSolr() {
        assertTrue(searchService instanceof SolrSearchServiceImpl);
    }

    @Test(dependsOnMethods = "searchServiceIsSolr")
    public void fullReindexSwapsPrimaryAndReindex() throws Exception {
        String before = primaryTarget();
        rebuildIndex(1);
        String afterFirst = primaryTarget();
        assertNotEquals(afterFirst, before, "The first reindex should swap the primary and reindex");
        assertEquals(primaryDocCount(), SolrTestCatalog.PRODUCTS.size());

        rebuildIndex(2);
        assertNotEquals(primaryTarget(), afterFirst, "The second reindex should swap back");
        assertEquals(primaryDocCount(), SolrTestCatalog.PRODUCTS.size());
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void keywordSearchWithFacets() throws Exception {
        SearchResult result = searchService.findSearchResults(criteria("habanero"));
        assertEquals(names(result), expectedNames(s -> s.matches("habanero")));

        Map<String, Integer> manufacturers = facetCounts(result, SolrTestCatalog.MANUFACTURER);
        assertEquals(manufacturers, countBy(s -> s.matches("habanero"), Spec::manufacturer));
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void priceRangeFacet() throws Exception {
        SearchResult result = searchService.findSearchResults(criteria("sauce"));
        Map<String, Integer> ranges = facetCounts(result, SolrTestCatalog.PRICE);
        for (BigDecimal[] range : SolrTestCatalog.PRICE_RANGES) {
            long expected = SolrTestCatalog.PRODUCTS.stream()
                    .filter(s -> s.matches("sauce"))
                    .filter(s -> s.priceValue().compareTo(range[0]) >= 0
                            && (range[1] == null || s.priceValue().compareTo(range[1]) < 0))
                    .count();
            String key = ranges.keySet().stream()
                    .filter(k -> k.contains(range[0].toPlainString()) && k.contains(range[1] == null ? "null" : range[1].toPlainString()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("No facet range for " + range[0] + "-" + range[1] + " in " + ranges));
            assertEquals(ranges.get(key).intValue(), (int) expected, "Products in price range " + key);
        }
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void sortByPrice() throws Exception {
        SearchCriteria criteria = criteria("sauce");
        criteria.setSortQuery(SolrTestCatalog.PRICE + " asc");
        criteria.setPageSize(50);
        List<BigDecimal> prices = searchService.findSearchResults(criteria).getProducts().stream()
                .map(p -> p.getDefaultSku().getRetailPrice().getAmount())
                .collect(Collectors.toList());
        List<BigDecimal> sorted = new ArrayList<>(prices);
        sorted.sort(BigDecimal::compareTo);
        assertEquals(prices, sorted);
        assertEquals(prices.size(), SolrTestCatalog.PRODUCTS.stream().filter(s -> s.matches("sauce")).count());
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void paging() throws Exception {
        long total = SolrTestCatalog.PRODUCTS.stream().filter(s -> s.matches("sauce")).count();
        Set<Long> seen = new HashSet<>();
        int pages = (int) Math.ceil(total / (double) PAGE_SIZE);
        for (int page = 1; page <= pages; page++) {
            SearchCriteria criteria = criteria("sauce");
            criteria.setPage(page);
            SearchResult result = searchService.findSearchResults(criteria);
            assertEquals(result.getTotalResults().intValue(), (int) total);
            int expectedOnPage = (int) Math.min(PAGE_SIZE, total - (long) (page - 1) * PAGE_SIZE);
            assertEquals(result.getProducts().size(), expectedOnPage, "Products on page " + page);
            result.getProducts().forEach(p -> seen.add(p.getId()));
        }
        assertEquals(seen.size(), (int) total);
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void filterByFacet() throws Exception {
        SearchCriteria criteria = criteria("sauce");
        Map<String, String[]> filter = new HashMap<>();
        filter.put(SolrTestCatalog.MANUFACTURER, new String[] {"Dave"});
        criteria.setFilterCriteria(filter);
        SearchResult result = searchService.findSearchResults(criteria);
        assertEquals(names(result), expectedNames(s -> s.matches("sauce") && s.manufacturer().equals("Dave")));
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void noResults() throws Exception {
        SearchResult result = searchService.findSearchResults(criteria("zzzunknownzzz"));
        assertEquals(result.getTotalResults().intValue(), 0);
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void categoryBrowse() throws Exception {
        Category hotSauces = category(SolrTestCatalog.HOT_SAUCES);
        SearchCriteria criteria = criteria(null);
        criteria.setCategory(hotSauces);
        criteria.setSearchExplicitCategory(true);
        criteria.setPageSize(50);
        SearchResult result = searchService.findExplicitSearchResultsByCategory(hotSauces, criteria);
        assertEquals(names(result), expectedNames(s -> s.category().equals(SolrTestCatalog.HOT_SAUCES)));
        assertEquals(facetCounts(result, SolrTestCatalog.MANUFACTURER),
                countBy(s -> s.category().equals(SolrTestCatalog.HOT_SAUCES), Spec::manufacturer));
    }

    @Test(dependsOnMethods = "fullReindexSwapsPrimaryAndReindex")
    public void categoryWithKeyword() throws Exception {
        Category giftCards = category(SolrTestCatalog.GIFT_CARDS);
        SearchCriteria criteria = criteria("holiday");
        criteria.setCategory(giftCards);
        SearchResult result = searchService.findSearchResultsByCategoryAndQuery(giftCards, "holiday", criteria);
        assertEquals(names(result), expectedNames(s -> s.category().equals(SolrTestCatalog.GIFT_CARDS) && s.matches("holiday")));
    }

    @Test(dependsOnMethods = {"keywordSearchWithFacets", "priceRangeFacet", "sortByPrice", "paging", "filterByFacet",
            "noResults", "categoryBrowse", "categoryWithKeyword"})
    public void incrementalIndexUpdate() throws Exception {
        Product product = findProduct("Heat Cap");
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Product managed = catalogService.findProductById(product.getId());
            managed.getDefaultSku().setLongDescription("Baseball cap with a carolinareaper print");
            catalogService.saveSku(managed.getDefaultSku());
        });
        Product updated = catalogService.findProductById(product.getId());
        LOG.info("Incremental update of product " + updated.getId() + " with the legacy indexer");
        solrConfiguration.getServer().deleteByQuery(solrConfiguration.getQueryCollectionName(), "productId:" + updated.getId());
        solrIndexService.performCachedOperation(() -> solrIndexService.buildIncrementalIndex(
                solrConfiguration.getQueryCollectionName(), List.of(updated), solrConfiguration.getServer()));
        solrIndexService.commit(solrConfiguration.getQueryCollectionName(), solrConfiguration.getServer());

        SearchResult result = searchService.findSearchResults(criteria("carolinareaper"));
        assertEquals(names(result), Set.of("Heat Cap"));
        assertEquals(primaryDocCount(), SolrTestCatalog.PRODUCTS.size());
    }

    /**
     * The framework's queued indexer only implements incremental updates; its full reindex is completed by the
     * Enterprise and Multi-Tenant command handlers. The command runs on the test thread so that failures surface here.
     */
    @Test(dependsOnMethods = "incrementalIndexUpdate")
    public void commandHandlerIncrementalUpdate() throws Exception {
        if (!supportsCommandHandler()) {
            throw new SkipException("The queued indexer needs clients that resolve collections by name");
        }
        AbstractSolrIndexUpdateServiceImpl.shutdownAll();
        Product product = findProduct("Heat Socks");
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            Product managed = catalogService.findProductById(product.getId());
            managed.getDefaultSku().setLongDescription("Wool socks with a trinidadmoruga pattern");
            catalogService.saveSku(managed.getDefaultSku());
        });
        Product updated = catalogService.findProductById(product.getId());
        List<SolrInputDocument> documents = new ArrayList<>();
        solrIndexService.performCachedOperation(() -> {
            solrIndexDao.populateProductCatalogStructure(List.of(updated.getId()), SolrIndexCachedOperation.getCache());
            documents.add(catalogCommandHandler.buildDocument(updated));
        });
        LOG.info("Incremental update of product " + updated.getId() + " with the queued indexer's command handler");
        executeCommand(new IncrementalUpdateCommand(documents, List.of("productId:" + updated.getId())));
        assertEquals(names(searchService.findSearchResults(criteria("trinidadmoruga"))), Set.of("Heat Socks"));
        assertEquals(names(searchService.findSearchResults(criteria("carolinareaper"))), Set.of("Heat Cap"));
        assertEquals(primaryDocCount(), SolrTestCatalog.PRODUCTS.size());
    }

    /**
     * Builds the index when a test runs on its own, without the full reindex test before it.
     */
    protected void ensureIndexed() throws Exception {
        if (primaryDocCount() == 0) {
            rebuildIndex(0);
        }
    }

    protected void rebuildIndex(int run) throws Exception {
        LOG.info("Full reindex " + run + " started, primary is " + primaryTarget());
        long start = System.currentTimeMillis();
        solrIndexService.rebuildIndex();
        LOG.info("Full reindex " + run + " finished in " + (System.currentTimeMillis() - start) + " ms, primary is "
                + primaryTarget() + " with " + primaryDocCount() + " documents");
    }

    protected SearchCriteria criteria(String query) {
        SearchCriteria criteria = new SearchCriteria();
        criteria.setQuery(query);
        criteria.setPage(1);
        criteria.setPageSize(PAGE_SIZE);
        criteria.setFilterCriteria(new HashMap<>());
        return criteria;
    }

    /**
     * Runs a command on the test thread. The background command thread is stopped first; it releases the command lock
     * once its current poll times out.
     */
    protected void executeCommand(SolrUpdateCommand command) throws Exception {
        long deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(30);
        while (true) {
            try {
                catalogCommandHandler.executeCommand(command);
                return;
            } catch (ServiceException e) {
                if (!e.getMessage().startsWith("Unable to immediately acquire a command lock")
                        || System.currentTimeMillis() > deadline) {
                    throw e;
                }
                Thread.sleep(250);
            }
        }
    }

    protected long primaryDocCount() throws Exception {
        ModifiableSolrParams params = new ModifiableSolrParams().set("q", "*:*").set("rows", 0);
        return solrConfiguration.getServer().query(solrConfiguration.getQueryCollectionName(), params)
                .getResults().getNumFound();
    }

    protected Category category(String name) {
        return catalogService.findCategoryById(categories.get(name).getId());
    }

    protected Product findProduct(String name) {
        return catalogService.findProductsByName(name).get(0);
    }

    protected Set<String> names(SearchResult result) {
        if (result.getProducts() == null) {
            return Set.of();
        }
        return result.getProducts().stream().map(Product::getName).collect(Collectors.toSet());
    }

    protected Set<String> expectedNames(Predicate<Spec> filter) {
        return SolrTestCatalog.PRODUCTS.stream().filter(filter).map(Spec::name).collect(Collectors.toSet());
    }

    protected Map<String, Integer> countBy(Predicate<Spec> filter, java.util.function.Function<Spec, String> key) {
        return SolrTestCatalog.PRODUCTS.stream().filter(filter)
                .collect(Collectors.groupingBy(key, Collectors.summingInt(s -> 1)));
    }

    protected Map<String, Integer> facetCounts(SearchResult result, String abbreviation) {
        SearchFacetDTO facet = result.getFacets().stream()
                .filter(f -> abbreviation.equals(f.getFacet().getField().getAbbreviation()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No facet " + abbreviation));
        boolean ranges = Boolean.TRUE.equals(facet.getFacet().getUseFacetRanges());
        Map<String, Integer> counts = new HashMap<>();
        for (SearchFacetResultDTO value : facet.getFacetValues()) {
            int quantity = value.getQuantity() == null ? 0 : value.getQuantity();
            if (ranges || quantity > 0) {
                counts.put(ranges ? value.getUnencodedValueKey() : value.getValue(), quantity);
            }
        }
        return counts;
    }
}
