/*-
 * #%L
 * BroadleafCommerce Framework Web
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
package org.broadleafcommerce.core.web.controller.account;

import org.broadleafcommerce.profile.core.domain.Customer;
import org.broadleafcommerce.profile.core.domain.CustomerImpl;
import org.broadleafcommerce.profile.web.core.form.RegisterCustomerForm;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.MutablePropertyValues;
import org.springframework.web.bind.WebDataBinder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Registration must not take the customer's id or account state from request parameters.
 */
public class BroadleafRegisterControllerBindingTest {

    private final BroadleafRegisterController controller = new BroadleafRegisterController();

    private RegisterCustomerForm bind(Customer customer, MutablePropertyValues values) {
        RegisterCustomerForm form = new RegisterCustomerForm();
        form.setCustomer(customer);
        WebDataBinder binder = new WebDataBinder(form, "registrationForm");
        controller.initRegistrationBinder(binder);
        binder.bind(values);
        return form;
    }

    private MutablePropertyValues registrationValues() {
        MutablePropertyValues values = new MutablePropertyValues();
        values.add("customer.emailAddress", "attacker@example.com");
        values.add("customer.firstName", "Pat");
        values.add("password", "Passw0rd!x");
        values.add("passwordConfirm", "Passw0rd!x");
        return values;
    }

    @Test
    public void customerIdIsNotBoundForNewCustomer() {
        MutablePropertyValues values = registrationValues();
        values.add("customer.id", "1400");

        RegisterCustomerForm form = bind(new CustomerImpl(), values);

        Assertions.assertNull(form.getCustomer().getId());
        Assertions.assertEquals("attacker@example.com", form.getCustomer().getEmailAddress());
        Assertions.assertEquals("Pat", form.getCustomer().getFirstName());
        Assertions.assertEquals("Passw0rd!x", form.getPassword());
    }

    @Test
    public void anonymousCustomerKeepsItsOwnId() {
        Customer anonymous = new CustomerImpl();
        anonymous.setId(77L);
        MutablePropertyValues values = registrationValues();
        values.add("customer.id", "1400");

        RegisterCustomerForm form = bind(anonymous, values);

        Assertions.assertEquals(Long.valueOf(77L), form.getCustomer().getId());
    }

    @Test
    public void accountStateFieldsAreNotBound() {
        MutablePropertyValues values = registrationValues();
        values.add("customer.taxExemptionCode", "EXEMPT");
        values.add("customer.deactivated", "true");
        values.add("customer.passwordChangeRequired", "true");
        values.add("customer.externalId", "ext-1");
        values.add("customer.password", "precomputed-hash");

        RegisterCustomerForm form = bind(new CustomerImpl(), values);
        Customer customer = form.getCustomer();

        Assertions.assertNull(customer.getTaxExemptionCode());
        Assertions.assertFalse(customer.isDeactivated());
        Assertions.assertFalse(customer.isPasswordChangeRequired());
        Assertions.assertNull(customer.getExternalId());
        Assertions.assertNull(customer.getPassword());
    }

    /**
     * Spring resolves a property name with its first letter in either case ({@code customer.Id} binds the
     * {@code id} property), and before Spring 5.2.21/5.3.19 the disallowed-fields check was case-sensitive.
     */
    private static final String[] ID_PARAMETERS = {
            "customer.id", "customer.Id", "Customer.id", "Customer.Id", "!customer.Id", "!Customer.id"
    };

    private static final String[] TAX_EXEMPTION_PARAMETERS = {
            "customer.taxExemptionCode", "customer.TaxExemptionCode", "Customer.taxExemptionCode",
            "Customer.TaxExemptionCode", "!customer.TaxExemptionCode"
    };

    private Long bindIdOntoAnonymousCustomer(String parameter, boolean restrictBinding) {
        Customer anonymous = new CustomerImpl();
        anonymous.setId(77L);
        RegisterCustomerForm form = new RegisterCustomerForm();
        form.setCustomer(anonymous);
        WebDataBinder binder = new WebDataBinder(form, "registrationForm");
        if (restrictBinding) {
            controller.initRegistrationBinder(binder);
        }
        MutablePropertyValues values = registrationValues();
        values.add(parameter, "1400");
        binder.bind(values);
        return form.getCustomer().getId();
    }

    @Test
    public void caseVariantsOfProtectedFieldsAreNotBound() {
        List<String> bound = new ArrayList<>();
        for (String parameter : ID_PARAMETERS) {
            if (!Long.valueOf(77L).equals(bindIdOntoAnonymousCustomer(parameter, true))) {
                bound.add(parameter);
            }
        }
        for (String parameter : TAX_EXEMPTION_PARAMETERS) {
            MutablePropertyValues values = registrationValues();
            values.add(parameter, "EXEMPT");
            if (bind(new CustomerImpl(), values).getCustomer().getTaxExemptionCode() != null) {
                bound.add(parameter);
            }
        }
        Assertions.assertEquals(Collections.emptyList(), bound);
    }

    /**
     * Control for {@link #caseVariantsOfProtectedFieldsAreNotBound()}: without the restriction every variant does
     * bind, so the test above exercises real binding paths.
     */
    @Test
    public void caseVariantsBindWithoutRestriction() {
        List<String> notBound = new ArrayList<>();
        for (String parameter : ID_PARAMETERS) {
            if (!Long.valueOf(1400L).equals(bindIdOntoAnonymousCustomer(parameter, false))) {
                notBound.add(parameter);
            }
        }
        Assertions.assertEquals(Collections.emptyList(), notBound);
    }

    @Test
    public void existingDisallowedFieldsAreKept() {
        WebDataBinder binder = new WebDataBinder(new RegisterCustomerForm(), "registrationForm");
        binder.setDisallowedFields("redirectUrl");

        controller.initRegistrationBinder(binder);

        Assertions.assertTrue(Arrays.asList(binder.getDisallowedFields()).contains("redirectUrl"));
        Assertions.assertTrue(Arrays.asList(binder.getDisallowedFields()).contains("customer.id"));
    }
}
