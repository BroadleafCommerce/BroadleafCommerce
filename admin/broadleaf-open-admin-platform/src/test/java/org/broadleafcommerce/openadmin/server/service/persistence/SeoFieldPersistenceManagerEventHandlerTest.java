/*-
 * #%L
 * BroadleafCommerce Open Admin Platform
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
package org.broadleafcommerce.openadmin.server.service.persistence;

import org.broadleafcommerce.openadmin.dto.Entity;
import org.broadleafcommerce.openadmin.dto.PersistencePackage;
import org.broadleafcommerce.openadmin.dto.Property;
import org.broadleafcommerce.openadmin.server.service.persistence.validation.SeoFieldExpressionValidator;
import org.junit.Before;
import org.junit.Test;

import static org.broadleafcommerce.openadmin.server.service.persistence.SeoFieldPersistenceManagerEventHandler.INVALID_SEO_VALUE_MESSAGE_KEY;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Verifies that the handler flags expression syntax in SEO fields and SEO-named attributes while leaving ordinary
 * values and non-SEO fields alone (HS #59175).
 */
public class SeoFieldPersistenceManagerEventHandlerTest {

    private SeoFieldPersistenceManagerEventHandler handler;

    @Before
    public void setUp() {
        handler = new SeoFieldPersistenceManagerEventHandler();
        // A small representative pattern is enough here; the shipped regex is exercised by SeoFieldExpressionValidatorTest.
        handler.seoFieldExpressionValidator =
                new SeoFieldExpressionValidator("[$#@]\\{|#seoElement|@[A-Za-z_][\\w]*\\s*\\(|\\bT\\s*\\(");
    }

    private PersistencePackage packageWith(Property... properties) {
        Entity entity = new Entity();
        entity.setProperties(properties);
        PersistencePackage persistencePackage = new PersistencePackage();
        persistencePackage.setEntity(entity);
        return persistencePackage;
    }

    private static boolean hasErrorOn(PersistencePackage pp, String field) {
        return pp.getEntity().getPropertyValidationErrors().containsKey(field);
    }

    @Test
    public void flagsExpressionInSeoField() throws Exception {
        PersistencePackage pp = packageWith(
                new Property("metaTitle", "#seoElement.getTitle(product)"),
                new Property("metaDescription", "Shop for great sauce."));

        handler.preUpdate(null, pp);

        assertTrue(pp.getEntity().isValidationFailure());
        assertTrue(hasErrorOn(pp, "metaTitle"));
        assertFalse(hasErrorOn(pp, "metaDescription"));
    }

    @Test
    public void allowsOrdinarySeoFieldValues() throws Exception {
        PersistencePackage pp = packageWith(
                new Property("metaTitle", "Sudden Death Sauce - Hot Sauces"),
                new Property("metaDescription", "Shop for Sudden Death Sauce at TheHeatClinic.com."),
                new Property("canonicalUrl", "/hot-sauces/sudden-death"));

        handler.preAdd(null, pp);

        assertFalse(pp.getEntity().isValidationFailure());
    }

    @Test
    public void flagsExpressionInSeoNamedAttributeValue() throws Exception {
        PersistencePackage pp = packageWith(
                new Property("name", "og:title"),
                new Property("value", "${7*7}"));

        handler.preUpdate(null, pp);

        assertTrue(hasErrorOn(pp, "value"));
    }

    @Test
    public void allowsOrdinarySeoNamedAttributeValue() throws Exception {
        PersistencePackage pp = packageWith(
                new Property("name", "twitter:title"),
                new Property("value", "Great Product"));

        handler.preUpdate(null, pp);

        assertFalse(pp.getEntity().isValidationFailure());
    }

    @Test
    public void ignoresNonSeoAttribute() throws Exception {
        // A non-SEO attribute (name not in the SEO set) is not checked, even if its value looks like an expression.
        PersistencePackage pp = packageWith(
                new Property("name", "heatRange"),
                new Property("value", "${7*7}"));

        handler.preUpdate(null, pp);

        assertFalse(pp.getEntity().isValidationFailure());
    }

    @Test
    public void entityNamePropertyIsNotTreatedAsAnAttributeName() throws Exception {
        // Product/Category carry a "name" property holding the entity name; it must not be read as an attribute key.
        PersistencePackage pp = packageWith(
                new Property("name", "Sudden Death Sauce"),
                new Property("metaTitle", "Sudden Death Sauce"));

        handler.preUpdate(null, pp);

        assertFalse(pp.getEntity().isValidationFailure());
    }

    @Test
    public void usesTheConfiguredMessageKey() throws Exception {
        PersistencePackage pp = packageWith(new Property("metaTitle", "#seoElement"));

        handler.preUpdate(null, pp);

        assertEquals(INVALID_SEO_VALUE_MESSAGE_KEY,
                pp.getEntity().getPropertyValidationErrors().get("metaTitle").get(0));
    }

    @Test
    public void nullEntityIsIgnored() throws Exception {
        handler.preUpdate(null, new PersistencePackage());
        handler.preAdd(null, null);
        // no exception
    }

}
