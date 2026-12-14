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

import org.broadleafcommerce.common.locale.domain.Locale;
import org.broadleafcommerce.common.locale.domain.LocaleImpl;
import org.broadleafcommerce.common.money.Money;
import org.broadleafcommerce.core.catalog.domain.Category;
import org.broadleafcommerce.core.catalog.domain.CategoryImpl;
import org.broadleafcommerce.core.catalog.domain.CategoryProductXref;
import org.broadleafcommerce.core.catalog.domain.CategoryProductXrefImpl;
import org.broadleafcommerce.core.catalog.domain.Product;
import org.broadleafcommerce.core.catalog.domain.ProductImpl;
import org.broadleafcommerce.core.catalog.domain.Sku;
import org.broadleafcommerce.core.catalog.domain.SkuImpl;
import org.broadleafcommerce.core.catalog.service.CatalogService;
import org.broadleafcommerce.core.search.domain.CategorySearchFacet;
import org.broadleafcommerce.core.search.domain.CategorySearchFacetImpl;
import org.broadleafcommerce.core.search.domain.Field;
import org.broadleafcommerce.core.search.domain.FieldEntity;
import org.broadleafcommerce.core.search.domain.FieldImpl;
import org.broadleafcommerce.core.search.domain.IndexField;
import org.broadleafcommerce.core.search.domain.IndexFieldImpl;
import org.broadleafcommerce.core.search.domain.IndexFieldType;
import org.broadleafcommerce.core.search.domain.IndexFieldTypeImpl;
import org.broadleafcommerce.core.search.domain.SearchFacet;
import org.broadleafcommerce.core.search.domain.SearchFacetImpl;
import org.broadleafcommerce.core.search.domain.SearchFacetRange;
import org.broadleafcommerce.core.search.domain.SearchFacetRangeImpl;
import org.broadleafcommerce.core.search.domain.solr.FieldType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;

/**
 * The catalog and search configuration indexed by the Solr integration tests. Expected search results are derived
 * from {@link #PRODUCTS}, so the assertions stay in sync with the data.
 */
public final class SolrTestCatalog {

    public static final String HOT_SAUCES = "Hot Sauces";
    public static final String GIFT_CARDS = "Gift Cards";
    public static final String APPAREL = "Apparel";

    public static final String NAME = "name";
    public static final String DESCRIPTION = "desc";
    public static final String MANUFACTURER = "mfg";
    public static final String PRICE = "price";

    public static final BigDecimal[][] PRICE_RANGES = {
            {new BigDecimal("0"), new BigDecimal("10")},
            {new BigDecimal("10"), new BigDecimal("25")},
            {new BigDecimal("25"), null}
    };

    public static final List<Spec> PRODUCTS = List.of(
            new Spec("Blair Habanero Sauce", "A fiery habanero sauce", HOT_SAUCES, "Blair", "6.99"),
            new Spec("Blair Chipotle Sauce", "Smoky chipotle sauce", HOT_SAUCES, "Blair", "7.99"),
            new Spec("Blair Jalapeno Sauce", "Mild jalapeno sauce", HOT_SAUCES, "Blair", "5.49"),
            new Spec("Blair Ghost Sauce", "Extreme ghost pepper sauce", HOT_SAUCES, "Blair", "12.99"),
            new Spec("Dave Habanero Sauce", "Classic habanero sauce", HOT_SAUCES, "Dave", "8.99"),
            new Spec("Dave Garlic Sauce", "Garlic and pepper sauce", HOT_SAUCES, "Dave", "9.49"),
            new Spec("Dave Insanity Sauce", "The original insanity sauce", HOT_SAUCES, "Dave", "14.99"),
            new Spec("Dave Lime Sauce", "Tangy lime sauce", HOT_SAUCES, "Dave", "6.49"),
            new Spec("Zesty Habanero Sauce", "Sweet habanero sauce", HOT_SAUCES, "Zesty", "4.99"),
            new Spec("Zesty Mango Sauce", "Mango and pepper sauce", HOT_SAUCES, "Zesty", "5.99"),
            new Spec("Zesty Scorpion Sauce", "Scorpion pepper sauce", HOT_SAUCES, "Zesty", "19.99"),
            new Spec("Zesty Verde Sauce", "Green tomatillo sauce", HOT_SAUCES, "Zesty", "7.49"),
            new Spec("Gift Card Five", "Gift card worth five dollars", GIFT_CARDS, "Broadleaf", "5.00"),
            new Spec("Gift Card Ten", "Gift card worth ten dollars", GIFT_CARDS, "Broadleaf", "10.00"),
            new Spec("Gift Card Twenty", "Gift card worth twenty dollars", GIFT_CARDS, "Broadleaf", "20.00"),
            new Spec("Gift Card Fifty", "Gift card worth fifty dollars", GIFT_CARDS, "Broadleaf", "50.00"),
            new Spec("Gift Card Hundred", "Gift card worth one hundred dollars", GIFT_CARDS, "Broadleaf", "100.00"),
            new Spec("Gift Card Holiday", "Holiday gift card", GIFT_CARDS, "Broadleaf", "25.00"),
            new Spec("Heat Logo Shirt", "Cotton shirt with logo", APPAREL, "Heat", "15.00"),
            new Spec("Heat Flame Shirt", "Cotton shirt with flames", APPAREL, "Heat", "18.00"),
            new Spec("Heat Hoodie", "Warm hoodie", APPAREL, "Heat", "39.99"),
            new Spec("Heat Cap", "Baseball cap", APPAREL, "Heat", "12.00"),
            new Spec("Heat Apron", "Kitchen apron", APPAREL, "Heat", "22.50"),
            new Spec("Heat Socks", "Wool socks", APPAREL, "Heat", "9.99")
    );

    private SolrTestCatalog() {
    }

    /**
     * Saves the search configuration and the catalog; must run inside a transaction.
     */
    public static Map<String, Category> create(EntityManager em, CatalogService catalogService) {
        ensureDefaultLocale(em);

        IndexFieldType name = indexField(em, "defaultSku.name", NAME, true, FieldType.TEXT, FieldType.STRING).get(1);
        indexField(em, "defaultSku.longDescription", DESCRIPTION, true, FieldType.TEXT);
        IndexFieldType manufacturer = indexField(em, "manufacturer", MANUFACTURER, false, FieldType.STRING).get(0);
        IndexFieldType price = indexField(em, "defaultSku.price", PRICE, false, FieldType.PRICE).get(0);

        SearchFacet manufacturerFacet = facet(em, manufacturer, "Manufacturer", 1, false);
        SearchFacet priceFacet = facet(em, price, "Price", 2, true);
        for (BigDecimal[] range : PRICE_RANGES) {
            SearchFacetRange facetRange = new SearchFacetRangeImpl();
            facetRange.setSearchFacet(priceFacet);
            facetRange.setMinValue(range[0]);
            facetRange.setMaxValue(range[1]);
            em.persist(facetRange);
            priceFacet.getSearchFacetRanges().add(facetRange);
        }

        Date activeStart = daysAgo(2);
        Map<String, Category> categories = new LinkedHashMap<>();
        for (Spec spec : PRODUCTS) {
            Category category = categories.computeIfAbsent(spec.category(), c -> {
                Category created = new CategoryImpl();
                created.setName(c);
                created.setUrl("/" + c.toLowerCase().replace(' ', '-'));
                created.setActiveStartDate(activeStart);
                return catalogService.saveCategory(created);
            });

            Sku sku = new SkuImpl();
            sku.setName(spec.name());
            sku.setLongDescription(spec.description());
            sku.setRetailPrice(new Money(new BigDecimal(spec.price())));
            sku.setActiveStartDate(activeStart);
            sku.setDiscountable(true);
            sku = catalogService.saveSku(sku);

            Product product = new ProductImpl();
            product.setDefaultSku(sku);
            product.setManufacturer(spec.manufacturer());
            product = catalogService.saveProduct(product);

            CategoryProductXref xref = new CategoryProductXrefImpl();
            xref.setCategory(category);
            xref.setProduct(product);
            xref.setDefaultReference(true);
            product.getAllParentCategoryXrefs().add(xref);
            category.getAllProductXrefs().add(xref);
            catalogService.saveProduct(product);
            categories.put(spec.category(), catalogService.saveCategory(category));
        }

        Category hotSauces = categories.get(HOT_SAUCES);
        int sequence = 1;
        for (SearchFacet facet : List.of(manufacturerFacet, priceFacet)) {
            CategorySearchFacet categoryFacet = new CategorySearchFacetImpl();
            categoryFacet.setCategory(hotSauces);
            categoryFacet.setSearchFacet(facet);
            categoryFacet.setSequence(BigDecimal.valueOf(sequence++));
            em.persist(categoryFacet);
            hotSauces.getSearchFacets().add(categoryFacet);
        }
        categories.put(HOT_SAUCES, catalogService.saveCategory(hotSauces));
        return categories;
    }

    protected static void ensureDefaultLocale(EntityManager em) {
        Long count = em.createQuery("select count(l) from " + LocaleImpl.class.getName() + " l", Long.class).getSingleResult();
        if (count == 0) {
            Locale locale = new LocaleImpl();
            locale.setLocaleCode("en_US");
            locale.setFriendlyName("English US");
            locale.setDefaultFlag(true);
            em.persist(locale);
        }
    }

    protected static List<IndexFieldType> indexField(EntityManager em, String property, String abbreviation,
            boolean searchable, FieldType... types) {
        Field field = new FieldImpl();
        field.setEntityType(FieldEntity.PRODUCT);
        field.setPropertyName(property);
        field.setAbbreviation(abbreviation);
        field.setFriendlyName(abbreviation);
        field.setTranslatable(false);
        em.persist(field);

        IndexField indexField = new IndexFieldImpl();
        indexField.setField(field);
        indexField.setSearchable(searchable);
        em.persist(indexField);

        List<IndexFieldType> fieldTypes = new ArrayList<>();
        for (FieldType type : types) {
            IndexFieldType fieldType = new IndexFieldTypeImpl();
            fieldType.setIndexField(indexField);
            fieldType.setFieldType(type);
            em.persist(fieldType);
            fieldTypes.add(fieldType);
        }
        indexField.setFieldTypes(fieldTypes);
        return fieldTypes;
    }

    protected static SearchFacet facet(EntityManager em, IndexFieldType fieldType, String label, int priority,
            boolean useRanges) {
        SearchFacet facet = new SearchFacetImpl();
        facet.setFieldType(fieldType);
        facet.setName(label);
        facet.setLabel(label);
        facet.setShowOnSearch(true);
        facet.setSearchDisplayPriority(priority);
        facet.setCanMultiselect(true);
        facet.setUseFacetRanges(useRanges);
        facet.setSearchFacetRanges(new ArrayList<>());
        em.persist(facet);
        return facet;
    }

    protected static Date daysAgo(int days) {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_YEAR, -days);
        return calendar.getTime();
    }

    /**
     * One catalog product.
     */
    public record Spec(String name, String description, String category, String manufacturer, String price) {

        public BigDecimal priceValue() {
            return new BigDecimal(price);
        }

        public boolean matches(String word) {
            String lower = word.toLowerCase();
            return name.toLowerCase().contains(lower) || description.toLowerCase().contains(lower);
        }
    }
}
