/*-
 * #%L
 * BroadleafCommerce Profile Web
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
package org.broadleafcommerce.profile.web.core.form;

import org.apache.commons.lang3.StringUtils;
import org.broadleafcommerce.profile.core.domain.Customer;
import org.springframework.web.bind.WebDataBinder;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RegisterCustomerForm implements Serializable {
    protected static final long serialVersionUID = 1L;

    /**
     * {@link Customer} properties that must never be bound from a storefront registration request. The customer on
     * this form is created on the server (a new customer, or the session's own anonymous customer), so its identity
     * and account state must not be taken from request parameters. Most importantly, binding {@code customer.id}
     * would let a request register over an existing customer's record.
     */
    public static final String[] DISALLOWED_CUSTOMER_FIELDS = {
            "customer.id",
            "customer.password",
            "customer.unencodedPassword",
            "customer.passwordChangeRequired",
            "customer.registered",
            "customer.deactivated",
            "customer.anonymous",
            "customer.cookied",
            "customer.loggedIn",
            "customer.preview",
            "customer.externalId",
            "customer.taxExemptionCode",
            "customer.auditable*",
            "customer.customerAttributes*",
            "customer.customerAddresses*",
            "customer.customerPayments*",
            "customer.customerPhones*",
            "customer.customerLocale*"
    };

    /**
     * Adds {@link #DISALLOWED_CUSTOMER_FIELDS} to the binder's disallowed fields, keeping any already configured.
     * Each field is added in every spelling Spring would bind it under (see {@link #firstLetterCaseVariants(String)}).
     */
    public static void disallowProtectedCustomerFields(WebDataBinder binder) {
        Set<String> disallowed = new LinkedHashSet<>();
        String[] existing = binder.getDisallowedFields();
        if (existing != null) {
            Collections.addAll(disallowed, existing);
        }
        for (String field : DISALLOWED_CUSTOMER_FIELDS) {
            disallowed.addAll(firstLetterCaseVariants(field));
        }
        binder.setDisallowedFields(disallowed.toArray(new String[0]));
    }

    /**
     * Spring resolves each segment of a property path with its first letter in either case ({@code customer.Id}
     * binds the {@code id} property), but before Spring 5.2.21/5.3.19 (CVE-2022-22968) {@code DataBinder} compared
     * disallowed fields case-sensitively. This returns the field with the first letter of every segment in both cases,
     * e.g. {@code customer.id}, {@code customer.Id}, {@code Customer.id} and {@code Customer.Id}.
     */
    protected static List<String> firstLetterCaseVariants(String field) {
        List<String> variants = Collections.singletonList("");
        String[] segments = field.split("\\.");
        for (int i = 0; i < segments.length; i++) {
            String separator = i == 0 ? "" : ".";
            List<String> next = new ArrayList<>();
            for (String prefix : variants) {
                next.add(prefix + separator + StringUtils.uncapitalize(segments[i]));
                next.add(prefix + separator + StringUtils.capitalize(segments[i]));
            }
            variants = next;
        }
        return variants;
    }

    protected Customer customer;
    protected String password;
    protected String passwordConfirm;
    protected String redirectUrl;

    public Customer getCustomer() {
        return customer;
    }
    
    public void setCustomer(Customer customer) {
        this.customer = customer;
    }
    
    public String getPassword() {
        return password;
    }
    
    public void setPassword(String password) {
        this.password = password;
    }
    
    public String getPasswordConfirm() {
        return passwordConfirm;
    }
    
    public void setPasswordConfirm(String passwordConfirm) {
        this.passwordConfirm = passwordConfirm;
    }
    
    public String getRedirectUrl() {
        return redirectUrl;
    }
    
    public void setRedirectUrl(String redirectUrl) {
        this.redirectUrl = redirectUrl;
    }
    
}
