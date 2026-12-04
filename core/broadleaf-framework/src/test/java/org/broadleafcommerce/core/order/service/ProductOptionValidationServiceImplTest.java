/*-
 * #%L
 * BroadleafCommerce Framework
 * %%
 * Copyright (C) 2009 - 2027 Broadleaf Commerce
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
package org.broadleafcommerce.core.order.service;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.broadleafcommerce.core.catalog.domain.Product;
import org.broadleafcommerce.core.catalog.domain.ProductImpl;
import org.broadleafcommerce.core.catalog.domain.ProductOption;
import org.broadleafcommerce.core.catalog.domain.ProductOptionImpl;
import org.broadleafcommerce.core.catalog.domain.ProductOptionValue;
import org.broadleafcommerce.core.catalog.domain.ProductOptionValueImpl;
import org.broadleafcommerce.core.catalog.domain.ProductOptionXref;
import org.broadleafcommerce.core.catalog.domain.ProductOptionXrefImpl;
import org.broadleafcommerce.core.catalog.service.type.ProductOptionType;
import org.broadleafcommerce.core.catalog.service.type.ProductOptionValidationType;
import org.broadleafcommerce.core.order.service.exception.ProductOptionValidationException;
import org.junit.Before;
import org.junit.Test;
import org.springframework.core.env.StandardEnvironment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for {@link ProductOptionValidationServiceImpl}.
 */
public class ProductOptionValidationServiceImplTest {

    private ProductOptionValidationServiceImpl service;

    @Before
    public void setUp() {
        service = new ProductOptionValidationServiceImpl();
        service.environment = new StandardEnvironment();
    }

    /**
     * An enumerated option (allowed values Red, Blue) and a free-text option (no allowed values).
     */
    private Product buildProduct() {
        ProductImpl product = new ProductImpl();
        product.setId(1L);

        ProductOptionImpl color = new ProductOptionImpl();
        color.setAttributeName("color");
        color.setAllowedValues(new ArrayList<>(Arrays.asList(optionValue("Red"), optionValue("Blue"))));

        ProductOptionImpl monogram = new ProductOptionImpl();
        monogram.setAttributeName("monogram"); // free text, no allowed values

        List<ProductOptionXref> xrefs = new ArrayList<>();
        xrefs.add(xref(color));
        xrefs.add(xref(monogram));
        product.setProductOptionXrefs(xrefs);
        return product;
    }

    private ProductOptionValue optionValue(String value) {
        ProductOptionValue optionValue = new ProductOptionValueImpl();
        optionValue.setAttributeValue(value);
        return optionValue;
    }

    private ProductOptionXref xref(ProductOption option) {
        ProductOptionXref xref = new ProductOptionXrefImpl();
        xref.setProductOption(option);
        return xref;
    }

    private Map<String, String> attributes(String... keyValues) {
        Map<String, String> attributes = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            attributes.put(keyValues[i], keyValues[i + 1]);
        }
        return attributes;
    }

    @Test
    public void testUnknownAttributeIsSkipped() {
        // not a product option on the product; it is a custom order item attribute and must not be rejected
        service.validateProductOptionAttributes(buildProduct(), attributes("size", "L"));
    }

    @Test
    public void testAllowedOptionValuePasses() {
        service.validateProductOptionAttributes(buildProduct(), attributes("color", "Red"));
    }

    @Test
    public void testDisallowedOptionValueIsRejected() {
        try {
            service.validateProductOptionAttributes(buildProduct(), attributes("color", "Purple"));
            fail("Expected a value outside the allowed values to be rejected");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("Purple"));
        }
    }

    @Test
    public void testUnknownAttributeSkippedButKnownOptionStillValidated() {
        try {
            service.validateProductOptionAttributes(buildProduct(), attributes("size", "L", "color", "Purple"));
            fail("Expected the disallowed value for a known option to be rejected");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("Purple"));
        }
    }

    @Test
    public void testFreeTextOptionValuePasses() {
        service.validateProductOptionAttributes(buildProduct(), attributes("monogram", "ABC"));
    }

    @Test
    public void testEmptyValueOnEnumeratedOptionPasses() {
        service.validateProductOptionAttributes(buildProduct(), attributes("color", ""));
    }

    @Test
    public void testNonEnumeratedOptionTypeIsExcludedEvenWithAllowedValues() {
        ProductImpl product = new ProductImpl();
        product.setId(1L);
        ProductOptionImpl engraving = new ProductOptionImpl();
        engraving.setAttributeName("engraving");
        engraving.setType(ProductOptionType.TEXT);
        engraving.setAllowedValues(new ArrayList<>(Arrays.asList(optionValue("Red"), optionValue("Blue"))));
        List<ProductOptionXref> xrefs = new ArrayList<>();
        xrefs.add(xref(engraving));
        product.setProductOptionXrefs(xrefs);

        service.validateProductOptionAttributes(product, attributes("engraving", "Anything"));
    }

    @Test
    public void testNullProductIsIgnored() {
        service.validateProductOptionAttributes(null, attributes("color", "Purple"));
    }

    @Test
    public void emptyValidationStringAcceptsAnyValue() {
        assertTrue(service.validate(regexOption(""), "Soccer"));
    }

    @Test
    public void nonMatchingValueIsRejectedForRealRegex() {
        try {
            service.validate(regexOption("[0-9]+"), "Soccer");
            fail("Expected a ProductOptionValidationException: 'Soccer' does not match [0-9]+");
        } catch (ProductOptionValidationException expected) {
            // expected
        }
    }

    @Test
    public void matchingValueIsAcceptedForRealRegex() {
        assertTrue(service.validate(regexOption("[A-Za-z]+"), "Soccer"));
    }

    private ProductOption regexOption(String validationString) {
        ProductOption option = new ProductOptionImpl();
        option.setAttributeName("sport");
        option.setRequired(false);
        option.setProductOptionValidationType(ProductOptionValidationType.REGEX);
        option.setValidationString(validationString);
        option.setErrorCode("INVALID_SPORT");
        option.setErrorMessage("Invalid value");
        return option;
    }

}
