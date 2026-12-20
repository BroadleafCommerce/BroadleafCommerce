/*-
 * #%L
 * BroadleafCommerce Admin Module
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
package org.broadleafcommerce.admin.server.service.handler;

import org.broadleafcommerce.admin.server.service.SkuMetadataCacheService;
import org.broadleafcommerce.core.catalog.domain.ProductOption;
import org.broadleafcommerce.core.catalog.domain.ProductOptionImpl;
import org.broadleafcommerce.core.catalog.domain.ProductOptionValue;
import org.broadleafcommerce.core.catalog.domain.ProductOptionValueImpl;
import org.broadleafcommerce.openadmin.dto.BasicFieldMetadata;
import org.broadleafcommerce.openadmin.dto.FieldMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkuCustomPersistenceHandlerTest {

    private TestSkuCustomPersistenceHandler handler;

    @BeforeEach
    void setUp() {
        handler = new TestSkuCustomPersistenceHandler();
        handler.skuMetadataCacheService = new SkuMetadataCacheService() {
            @Override
            public boolean useCache() {
                return false;
            }

            @Override
            public Map<String, Map<String, FieldMetadata>> getEntireCache() {
                return null;
            }

            @Override
            public String buildCacheKey(String productId) {
                return productId;
            }

            @Override
            public Map<String, FieldMetadata> getFromCache(String cacheKey) {
                return null;
            }

            @Override
            public boolean addToCache(String cacheKey, Map<String, FieldMetadata> metadata) {
                return false;
            }

            @Override
            public void invalidateFromCache(String cacheKey) {
            }
        };
    }

    @Test
    void requiredProductOptionIsMarkedRequired() {
        assertEquals(Boolean.TRUE, createExplicitFieldMetadata(true).getRequiredOverride());
        assertEquals(Boolean.TRUE, createToOneFieldMetadata(true).getRequiredOverride());
    }

    @Test
    void optionalProductOptionIsNotMarkedRequired() {
        assertEquals(Boolean.FALSE, createExplicitFieldMetadata(false).getRequiredOverride());
        assertEquals(Boolean.FALSE, createToOneFieldMetadata(false).getRequiredOverride());
    }

    @Test
    void nullProductOptionRequirementIsNotMarkedRequired() {
        assertEquals(Boolean.FALSE, createExplicitFieldMetadata(null).getRequiredOverride());
        assertEquals(Boolean.FALSE, createToOneFieldMetadata(null).getRequiredOverride());
    }

    private BasicFieldMetadata createExplicitFieldMetadata(Boolean required) {
        ProductOptionValue value = new ProductOptionValueImpl();
        value.setId(1L);
        value.setAttributeValue("Small");

        ProductOption option = new ProductOptionImpl();
        option.setId(10L);
        option.setLabel("Size");
        option.setRequired(required);
        option.setAllowedValues(List.of(value));

        return (BasicFieldMetadata) handler.createExplicitFieldMetadata(option, 0);
    }

    private BasicFieldMetadata createToOneFieldMetadata(Boolean required) {
        ProductOption option = new ProductOptionImpl();
        option.setId(10L);
        option.setLabel("Size");
        option.setRequired(required);

        handler.useToOneLookupSkuProductOptionValue = true;
        return (BasicFieldMetadata) handler.createIndividualOptionField(option, 0);
    }

    private static class TestSkuCustomPersistenceHandler extends SkuCustomPersistenceHandler {
        @Override
        protected String[] getPolymorphicClasses(Class<?> clazz, EntityManager em, boolean useCache) {
            return new String[]{clazz.getName()};
        }

        FieldMetadata createExplicitFieldMetadata(ProductOption option, int order) {
            useToOneLookupSkuProductOptionValue = false;
            return createExplicitEnumerationIndividualOptionField(option, order);
        }

        @Override
        protected FieldMetadata createToOneIndividualOptionField(ProductOption option, int order) {
            BasicFieldMetadata metadata = new BasicFieldMetadata();
            metadata.setRequiredOverride(getProductOptionRequiredOverride(option));
            return metadata;
        }
    }
}
