# Solr integration tests

End-to-end tests for catalog indexing and search against a real Solr server. Real Broadleaf services
(`SolrSearchServiceImpl`, `SolrIndexServiceImpl`, `SolrConfiguration`) talk through SolrJ to a Solr server that the
tests start themselves. The site context runs on the in-memory HSQL database. Expected results are computed from the
test catalog in `SolrTestCatalog`, not hard-coded.

The tests are off by default and run only with the `solr-integration-tests` Maven profile.

## Modes

Each mode runs in its own surefire execution, with its own JVM, Spring context and in-memory database. SolrCloud
starts from an empty cluster, and Broadleaf creates the collections and aliases.

| Test class               | Solr mode             | What a full reindex swaps                       |
|--------------------------|-----------------------|-------------------------------------------------|
| `SolrStandaloneSearchIT` | standalone (cores)    | `catalogs` / `catalogs_reindex` core instances  |
| `SolrCloudSearchIT`      | SolrCloud + ZooKeeper | `catalogs` / `catalogs_reindex` aliases         |

## Tests

Shared tests in `AbstractSolrSearchIT` run in both modes:

| Test                                | Checks                                                                        |
|-------------------------------------|-------------------------------------------------------------------------------|
| `searchServiceIsSolr`               | `blSearchService` is `SolrSearchServiceImpl`                                  |
| `fullReindexSwapsPrimaryAndReindex` | two full reindexes; each swaps primary and reindex; doc count = catalog size  |
| `keywordSearchWithFacets`           | keyword "habanero": result names and manufacturer facet counts                |
| `priceRangeFacet`                   | keyword "sauce": counts per price range (0-10, 10-25, 25+)                    |
| `sortByPrice`                       | keyword "sauce" sorted by price ascending                                     |
| `paging`                            | keyword "sauce", 5 per page: totals, page sizes, no duplicates                |
| `filterByFacet`                     | keyword "sauce" filtered by manufacturer "Dave"                               |
| `noResults`                         | an unknown keyword returns 0 results                                          |
| `categoryBrowse`                    | explicit browse of "Hot Sauces": products and manufacturer facet              |
| `categoryWithKeyword`               | "Gift Cards" with keyword "holiday"                                           |
| `incrementalIndexUpdate`            | legacy indexer: update a product, reindex it, find it by its new text         |
| `commandHandlerIncrementalUpdate`   | queued indexer `IncrementalUpdateCommand` (skipped in standalone mode)        |

Mode-specific tests:

| Test                                              | Checks                                                              |
|---------------------------------------------------|---------------------------------------------------------------------|
| `SolrStandaloneSearchIT.delegatingHttpSolrClient` | `DelegatingHttpSolrClient` with default and explicit collection     |
| `SolrCloudSearchIT.collectionsAndAliasesCreated`  | Broadleaf created both aliases and the collections behind them      |

Each mode has 13 tests. In standalone mode `commandHandlerIncrementalUpdate` is skipped, so 12 pass and 1 is skipped.

Not covered: the queued indexer full reindex (completed only by the Enterprise and Multi-Tenant handlers), typeahead,
OMS indexes (order, customer, fulfillment order), site collections, multiple locales, sandbox.

## How to run

Build the upstream modules and run both modes. Only the Solr tests run; the regular tests are skipped:

```bash
mvn test -am -pl integration -Psolr-integration-tests -DskipTests
```

Run one mode when the upstream modules are already installed in `~/.m2`:

```bash
mvn -pl integration -Psolr-integration-tests process-test-classes surefire:test@solr-standalone-tests
mvn -pl integration -Psolr-integration-tests process-test-classes surefire:test@solr-cloud-tests
```

Do not use `-Dtest=<class>`: it overrides each execution's includes, so the class runs in both executions.

### IntelliJ IDEA

1. Tick the Maven profile `solr-integration-tests` and reload the project.
2. Run a test class or method. Run one class at a time, because the classes share the in-memory database.

No `-javaagent` is needed: `SolrTestInstrumentation` installs the Spring instrumentation agent at runtime. On JDK 21+
this prints an "agent loaded dynamically" warning, which is harmless.

## Solr server

The tests download a Solr distribution once from archive.apache.org and cache it. They start Solr on a random port and
stop it when the JVM exits. The first download can take several minutes; later runs reuse the cache.

Each setting is read from a `-D` system property first, then from `src/test/resources/solr-test.properties`, then from
the default:

| Property                | Default                                    | Meaning                                         |
|-------------------------|--------------------------------------------|-------------------------------------------------|
| `solr.test.version`     | 9.11.0                                     | Solr server version to start                    |
| `solr.test.dist`        | none                                       | unpacked Solr distribution, no download         |
| `solr.test.javaHome`    | Java running the tests                     | Java used to run Solr (Solr 10 needs Java 21)   |
| `solr.test.cacheDir`    | `<java.io.tmpdir>/broadleaf-solr-test`     | download cache                                  |
| `solr.test.downloadUrl` | archive.apache.org                         | download URL pattern, `%1$s` is the version     |
| `solr.test.configDir`   | `solr/catalog/conf` on the test classpath  | catalog configset to use instead                |

Example, Solr 8 with JDK 17:

```bash
mvn -pl integration -Psolr-integration-tests process-test-classes surefire:test@solr-standalone-tests \
    -Dsolr.test.version=8.11.4 -Dsolr.test.javaHome=/path/to/jdk17
```

### Older Solr servers

Tested with SolrJ 9.10.1:

| Solr   | Standalone | SolrCloud                     | Notes                                                                   |
|--------|------------|-------------------------------|-------------------------------------------------------------------------|
| 9.11.0 | pass       | pass                          |                                                                         |
| 8.11.4 | pass       | pass                          | server on Java 11 or 17                                                 |
| 7.7.3  | pass       | pass with `-Dsolr.http1=true` | server on Java 8; Solr 7 has no HTTP/2                                  |
| 6.6.6  | pass       | pass with `-Dsolr.http1=true` | server on Java 8; configset without `ManagedSynonymGraphFilterFactory`  |

## Logging

The profile adds `slf4j-simple`. Levels are set in `src/test/resources/simplelogger.properties`: WARN by default,
INFO for `org.broadleafcommerce.test.solr` (download progress, Solr start, reindex timings and doc counts).

## Files

| File                                          | Purpose                                                            |
|-----------------------------------------------|--------------------------------------------------------------------|
| `SolrTestServer`                              | finds or downloads Solr, starts and stops it, `solr.test.*` settings |
| `SolrTestClients`                             | the only SolrJ-version-specific client code                        |
| `SolrStandaloneTestConfiguration`             | Spring wiring for standalone, like ReferenceSite                   |
| `SolrCloudTestConfiguration`                  | Spring wiring for SolrCloud, like ReferenceSite                    |
| `SolrTestCatalog`                             | 24 products in 3 categories, index fields, facets, locale          |
| `AbstractSolrSearchIT`                        | shared setup and tests                                             |
| `SolrStandaloneSearchIT`, `SolrCloudSearchIT` | mode-specific swap detection and extra tests                       |
| `SolrTestInstrumentation`                     | installs the Spring instrumentation agent at runtime               |
| `src/test/resources/solr/catalog/conf`        | catalog configset                                                  |
