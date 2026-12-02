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

import org.broadleafcommerce.common.exception.ServiceException;
import org.broadleafcommerce.openadmin.dto.Entity;
import org.broadleafcommerce.openadmin.dto.PersistencePackage;
import org.broadleafcommerce.openadmin.dto.Property;
import org.broadleafcommerce.openadmin.server.service.persistence.validation.SeoFieldExpressionValidator;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

import jakarta.annotation.Resource;

import static org.broadleafcommerce.openadmin.server.service.persistence.PersistenceManagerEventHandlerResponse.PersistenceManagerEventHandlerResponseStatus.HANDLED;
import static org.broadleafcommerce.openadmin.server.service.persistence.PersistenceManagerEventHandlerResponse.PersistenceManagerEventHandlerResponseStatus.NOT_HANDLED;

/**
 * Server-side guard that rejects Thymeleaf/SpEL expression syntax in admin-controlled SEO values on save (HS #59175).
 * <p>
 * The storefront now prints SEO values as escaped text and never evaluates them, so this is defence in depth: it keeps
 * a value that used to be an exploit payload from being stored at all. It validates, by property name rather than by
 * entity type, the SEO fields shared by the SEO-bearing entities (Product, Category, Page) and the SEO-named
 * name/value attributes (ProductAttribute, CategoryAttribute). A match records a field-level validation error, which
 * {@link PersistenceManagerImpl} turns into a {@code ValidationException} so the admin form re-renders with the error.
 * <p>
 * The forbidden pattern is configurable through the {@link SeoFieldExpressionValidator#FORBIDDEN_PATTERN_PROPERTY}
 * property, so an implementation can tighten or loosen it without replacing this bean.
 */
@Component("blSeoFieldPersistenceManagerEventHandler")
public class SeoFieldPersistenceManagerEventHandler extends PersistenceManagerEventHandlerAdapter {

    public static final String INVALID_SEO_VALUE_MESSAGE_KEY = "seoFieldTemplateExpressionInvalid";

    protected static final List<String> SEO_FIELD_NAMES = Arrays.asList("metaTitle", "metaDescription", "canonicalUrl");

    protected static final String ATTRIBUTE_NAME = "name";
    protected static final String ATTRIBUTE_VALUE = "value";
    protected static final List<String> SEO_ATTRIBUTE_NAMES = Arrays.asList("title", "metaDescription");
    protected static final List<String> SEO_ATTRIBUTE_PREFIXES = Arrays.asList("og:", "twitter:");

    @Resource(name = "blSeoFieldExpressionValidator")
    protected SeoFieldExpressionValidator seoFieldExpressionValidator;

    @Override
    public PersistenceManagerEventHandlerResponse preAdd(PersistenceManager persistenceManager,
                                                         PersistencePackage persistencePackage) throws ServiceException {
        return validateSeoFields(persistencePackage);
    }

    @Override
    public PersistenceManagerEventHandlerResponse preUpdate(PersistenceManager persistenceManager,
                                                            PersistencePackage persistencePackage) throws ServiceException {
        return validateSeoFields(persistencePackage);
    }

    protected PersistenceManagerEventHandlerResponse validateSeoFields(PersistencePackage persistencePackage) {
        Entity entity = persistencePackage == null ? null : persistencePackage.getEntity();
        if (entity == null) {
            return new PersistenceManagerEventHandlerResponse().withStatus(NOT_HANDLED);
        }

        boolean handled = false;

        // SEO fields carried directly on Product/Category/Page (matched by property name, not entity type).
        for (String fieldName : SEO_FIELD_NAMES) {
            String value = findValue(entity, fieldName);
            if (value != null) {
                handled = true;
                if (seoFieldExpressionValidator.containsTemplateExpression(value)) {
                    entity.addValidationError(fieldName, INVALID_SEO_VALUE_MESSAGE_KEY);
                }
            }
        }

        // SEO-named name/value attributes (e.g. title, metaDescription, og:*, twitter:*).
        String attributeName = findValue(entity, ATTRIBUTE_NAME);
        if (attributeName != null && isSeoAttributeName(attributeName)) {
            handled = true;
            if (seoFieldExpressionValidator.containsTemplateExpression(findValue(entity, ATTRIBUTE_VALUE))) {
                entity.addValidationError(ATTRIBUTE_VALUE, INVALID_SEO_VALUE_MESSAGE_KEY);
            }
        }

        return new PersistenceManagerEventHandlerResponse().withStatus(handled ? HANDLED : NOT_HANDLED);
    }

    protected boolean isSeoAttributeName(String attributeName) {
        if (SEO_ATTRIBUTE_NAMES.contains(attributeName)) {
            return true;
        }
        for (String prefix : SEO_ATTRIBUTE_PREFIXES) {
            if (attributeName.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    protected String findValue(Entity entity, String propertyName) {
        Property property = entity.findProperty(propertyName);
        return property == null ? null : property.getValue();
    }

}
