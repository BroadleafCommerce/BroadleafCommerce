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
package org.broadleafcommerce.core.search.domain;

import org.broadleafcommerce.core.catalog.domain.Category;
import org.broadleafcommerce.core.search.service.solr.SolrHelperService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Container that holds additional criteria to consider when performing searches for Products
 *
 * @author Andre Azzolini (apazzolini)
 */
public class SearchCriteria {

    public static String PAGE_SIZE_STRING = "pageSize";
    public static String PAGE_NUMBER = "page";
    public static String SORT_STRING = "sort";
    public static String QUERY_STRING = "q";
    public static String REQUEST_HANDLER = "qt";

    /**
     * Pattern for a syntactically safe Solr request handler path: a leading slash followed by one or more
     * path segments made up of word characters and hyphens. It disallows '.', '?', '&' and whitespace,
     * which blocks Solr path traversal (e.g. "/../admin/cores") and request-parameter injection through the
     * request handler. A value that is otherwise trusted but does not match this pattern must not be sent to
     * Solr as the request handler.
     */
    public static final Pattern SAFE_REQUEST_HANDLER_PATTERN =
            Pattern.compile("/[A-Za-z0-9_][A-Za-z0-9_\\-]*(/[A-Za-z0-9_][A-Za-z0-9_\\-]*)*");

    protected Integer page = 1;
    protected Integer pageSize;
    protected Integer startIndex;
    protected String sortQuery;
    protected String requestHandler;
    protected Map<String, String[]> filterCriteria = new HashMap<>();
    protected Collection<String> filterQueries = new ArrayList<>();

    /**
     * The category that the user searched on
     */
    protected Category category;

    /**
     * The query that the user actually typed into the search box, fully sanitized
     */
    protected String query;

    /**
     * Whether or not to do category filtering based on {@link SolrHelperService#getExplicitCategoryFieldName()} or
     * {@link SolrHelperService#getCategoryFieldName()}
     */
    protected boolean searchExplicitCategory = false;

    public Integer getPage() {
        return page;
    }

    public void setPage(Integer page) {
        this.page = page;
    }

    public Integer getPageSize() {
        return pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public Integer getStartIndex() {
        return startIndex;
    }

    public void setStartIndex(Integer startIndex) {
        this.startIndex = startIndex;
    }

    public String getSortQuery() {
        return sortQuery;
    }

    public void setSortQuery(String sortQuery) {
        this.sortQuery = sortQuery;
    }

    public Map<String, String[]> getFilterCriteria() {
        return filterCriteria;
    }

    public void setFilterCriteria(Map<String, String[]> filterCriteria) {
        this.filterCriteria = filterCriteria;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getQuery() {
        return query;
    }

    public void setQuery(String query) {
        this.query = query;
    }

    public boolean getSearchExplicitCategory() {
        return searchExplicitCategory;
    }

    public void setSearchExplicitCategory(boolean searchExplicitCategory) {
        this.searchExplicitCategory = searchExplicitCategory;
    }

    public String getRequestHandler() {
        return requestHandler;
    }

    public void setRequestHandler(String requestHandler) {
        this.requestHandler = requestHandler;
    }

    public Collection<String> getFilterQueries() {
        return filterQueries;
    }

    public void setFilterQueries(Collection<String> filterQueries) {
        this.filterQueries = filterQueries;
    }

    public void addFilterQuery(String query) {
        filterQueries.add(query);
    }

}
