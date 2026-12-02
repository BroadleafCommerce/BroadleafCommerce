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
package org.broadleafcommerce.openadmin.server.service.persistence.validation;

import org.junit.Test;

import java.io.InputStream;
import java.net.URL;
import java.util.Enumeration;
import java.util.Properties;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

/**
 * Verifies the shipped default forbidden-expression pattern (HS #59175): expression syntax is rejected while ordinary
 * SEO text, including strings that merely look like they have special characters, is allowed. The regex under test is
 * the exact value shipped in {@code config/bc/common.properties}, not a copy.
 */
public class SeoFieldExpressionValidatorTest {

    private SeoFieldExpressionValidator validatorFromShippedDefault() throws Exception {
        String regex = null;
        Enumeration<URL> resources = getClass().getClassLoader().getResources("config/bc/common.properties");
        while (resources.hasMoreElements()) {
            Properties properties = new Properties();
            try (InputStream in = resources.nextElement().openStream()) {
                properties.load(in);
            }
            if (properties.containsKey(SeoFieldExpressionValidator.FORBIDDEN_PATTERN_PROPERTY)) {
                regex = properties.getProperty(SeoFieldExpressionValidator.FORBIDDEN_PATTERN_PROPERTY);
                break;
            }
        }
        assertNotNull("seo.forbidden.template.expression.pattern must be shipped on the classpath", regex);
        return new SeoFieldExpressionValidator(regex);
    }

    @Test
    public void rejectsExpressionSyntax() throws Exception {
        SeoFieldExpressionValidator validator = validatorFromShippedDefault();

        assertTrue(validator.containsTemplateExpression("${7*7}"));
        assertTrue(validator.containsTemplateExpression("#{7*7}"));
        assertTrue(validator.containsTemplateExpression("#seoElement.getTitle(product)"));
        assertTrue(validator.containsTemplateExpression("#strings.toString(7)"));
        assertTrue(validator.containsTemplateExpression("some title #seoElement + (7*7)"));
        assertTrue(validator.containsTemplateExpression("@environment.getProperty('x')"));
        assertTrue(validator.containsTemplateExpression("@nosuchbean.foo()"));
        assertTrue(validator.containsTemplateExpression("T(java.lang.Runtime).getRuntime()"));
    }

    @Test
    public void allowsOrdinarySeoText() throws Exception {
        SeoFieldExpressionValidator validator = validatorFromShippedDefault();

        assertFalse(validator.containsTemplateExpression("Model T (1908)"));
        assertFalse(validator.containsTemplateExpression("C# Shop"));
        assertFalse(validator.containsTemplateExpression("#1 seller"));
        assertFalse(validator.containsTemplateExpression("Best #summer sale"));
        assertFalse(validator.containsTemplateExpression("info@example.com"));
        assertFalse(validator.containsTemplateExpression("Shop for Sudden Death Sauce at TheHeatClinic.com."));
        assertFalse(validator.containsTemplateExpression(""));
        assertFalse(validator.containsTemplateExpression(null));
    }

    @Test
    public void failsFastOnBlankPattern() {
        assertThrows(IllegalStateException.class, () -> new SeoFieldExpressionValidator(""));
        assertThrows(IllegalStateException.class, () -> new SeoFieldExpressionValidator("   "));
        assertThrows(IllegalStateException.class, () -> new SeoFieldExpressionValidator((String) null));
    }

}
