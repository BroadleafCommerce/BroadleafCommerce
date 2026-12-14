/*-
 * #%L
 * BroadleafCommerce Profile Web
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
package org.broadleafcommerce.profile.web.core.form;

import org.apache.commons.lang3.ArrayUtils;
import org.broadleafcommerce.profile.core.domain.Customer;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.web.bind.WebDataBinder;

import java.io.Serial;
import java.io.Serializable;

public class RegisterCustomerForm implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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
     */
    public static void disallowProtectedCustomerFields(WebDataBinder binder) {
        String[] existing = binder.getDisallowedFields();
        binder.setDisallowedFields(existing == null
                ? DISALLOWED_CUSTOMER_FIELDS.clone()
                : ArrayUtils.addAll(existing, DISALLOWED_CUSTOMER_FIELDS));
    }

    protected Customer customer;
    protected String password;
    protected String passwordConfirm;
    protected String redirectUrl;
    protected String providerId;
    protected OAuth2UserRequest oAuth2UserRequest;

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

    public String getProviderId() {
        return providerId;
    }

    public void setProviderId(String providerId) {
        this.providerId = providerId;
    }

    public OAuth2UserRequest getOAuth2UserRequest() {
        return oAuth2UserRequest;
    }

    public void setOAuth2UserRequest(OAuth2UserRequest oAuth2UserRequest) {
        this.oAuth2UserRequest = oAuth2UserRequest;
    }

}
