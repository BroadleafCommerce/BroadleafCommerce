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

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Detects Thymeleaf/SpEL expression syntax in admin-controlled SEO values (HS #59175).
 * <p>
 * The storefront prints SEO values as escaped text and never evaluates them, so rejecting these values on save is
 * defence in depth: it keeps stored data from containing what used to be an exploit payload. The forbidden syntax is
 * held as a regular expression in the {@value #FORBIDDEN_PATTERN_PROPERTY} property; a value that matches it anywhere
 * is considered an expression. See {@code config/bc/common.properties} for the default and what it matches.
 * <p>
 * The property is read through {@link Environment} rather than {@code @Value} on purpose: the pattern itself contains
 * expression openers ({@code ${}, #{}), so {@code @Value} would try to resolve it as a placeholder or SpEL expression.
 * A blank value fails fast, and an invalid regex fails fast through {@link Pattern#compile(String)}.
 */
@Component("blSeoFieldExpressionValidator")
public class SeoFieldExpressionValidator {

    public static final String FORBIDDEN_PATTERN_PROPERTY = "seo.forbidden.template.expression.pattern";

    protected final Pattern templateExpressionPattern;

    @Autowired
    public SeoFieldExpressionValidator(Environment environment) {
        this(environment.getRequiredProperty(FORBIDDEN_PATTERN_PROPERTY));
    }

    public SeoFieldExpressionValidator(String regex) {
        if (StringUtils.isBlank(regex)) {
            throw new IllegalStateException("Property '" + FORBIDDEN_PATTERN_PROPERTY + "' must not be blank");
        }
        this.templateExpressionPattern = Pattern.compile(regex);
    }

    /**
     * @return true when {@code value} contains forbidden template-expression syntax. Null is treated as not matching.
     */
    public boolean containsTemplateExpression(String value) {
        return value != null && templateExpressionPattern.matcher(value).find();
    }

    public String getRegex() {
        return templateExpressionPattern.pattern();
    }

}
