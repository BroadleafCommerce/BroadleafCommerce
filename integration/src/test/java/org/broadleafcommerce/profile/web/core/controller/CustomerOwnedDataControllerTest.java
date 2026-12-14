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
package org.broadleafcommerce.profile.web.core.controller;

import org.broadleafcommerce.common.web.BroadleafRequestContext;
import org.broadleafcommerce.core.web.controller.account.BroadleafManageCustomerPaymentsController;
import org.broadleafcommerce.profile.core.domain.Customer;
import org.broadleafcommerce.profile.core.domain.CustomerPayment;
import org.broadleafcommerce.profile.core.domain.CustomerPhone;
import org.broadleafcommerce.profile.core.domain.Phone;
import org.broadleafcommerce.profile.core.domain.PhoneImpl;
import org.broadleafcommerce.profile.core.service.CustomerPaymentService;
import org.broadleafcommerce.profile.core.service.CustomerPhoneService;
import org.broadleafcommerce.profile.core.service.CustomerService;
import org.broadleafcommerce.profile.web.controller.CustomerPhoneController;
import org.broadleafcommerce.profile.web.core.security.CustomerStateRequestProcessor;
import org.broadleafcommerce.test.TestNGSiteIntegrationSetup;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.ServletWebRequest;
import org.testng.Assert;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;

import javax.annotation.Resource;

/**
 * Verifies that the customer account handlers that change or remove a saved phone or saved payment by a
 * request-supplied id refuse to act on a record owned by a different customer.
 */
public class CustomerOwnedDataControllerTest extends TestNGSiteIntegrationSetup {

    private static final Long OWNER_ID = 990001L;
    private static final Long OTHER_ID = 990002L;

    @Resource
    private CustomerPhoneController customerPhoneController;
    @Resource
    private CustomerPhoneService customerPhoneService;
    @Resource
    private CustomerPaymentService customerPaymentService;
    @Resource
    private CustomerService customerService;

    @AfterMethod(alwaysRun = true)
    public void clearRequestContext() {
        BroadleafRequestContext.setBroadleafRequestContext(null);
    }

    @Test
    @Transactional
    public void deletePhoneRefusesAnotherCustomersPhone() {
        Customer owner = saveCustomer(OWNER_ID, "phoneOwner");
        Customer other = saveCustomer(OTHER_ID, "phoneOther");
        Long phoneId = savePhone(owner, "555-111-0001", "home").getId();

        customerPhoneController.deletePhone(phoneId, requestFor(other));
        Assert.assertNotNull(customerPhoneService.readCustomerPhoneById(phoneId),
                "Another customer was able to delete the owner's phone");

        customerPhoneController.deletePhone(phoneId, requestFor(owner));
        Assert.assertNull(customerPhoneService.readCustomerPhoneById(phoneId),
                "The owner was not able to delete their own phone");
    }

    @Test
    @Transactional
    public void makePhoneDefaultRefusesAnotherCustomersPhone() {
        Customer owner = saveCustomer(OWNER_ID, "phoneOwner");
        Customer other = saveCustomer(OTHER_ID, "phoneOther");
        CustomerPhone first = savePhone(owner, "555-111-0002", "home");
        CustomerPhone second = savePhone(owner, "555-111-0003", "work");
        Assert.assertTrue(first.getPhone().isDefault());
        Assert.assertFalse(second.getPhone().isDefault());

        customerPhoneController.makePhoneDefault(second.getId(), requestFor(other));
        Assert.assertFalse(customerPhoneService.readCustomerPhoneById(second.getId()).getPhone().isDefault(),
                "Another customer was able to change the owner's default phone");

        customerPhoneController.makePhoneDefault(second.getId(), requestFor(owner));
        Assert.assertTrue(customerPhoneService.readCustomerPhoneById(second.getId()).getPhone().isDefault(),
                "The owner was not able to change their own default phone");
    }

    @Test
    @Transactional
    public void removeCustomerPaymentRefusesAnotherCustomersPayment() {
        Customer owner = saveCustomer(OWNER_ID, "paymentOwner");
        Customer other = saveCustomer(OTHER_ID, "paymentOther");
        Long paymentId = savePayment(owner, "token-remove").getId();
        BroadleafManageCustomerPaymentsController controller = paymentsController();

        setActiveCustomer(other);
        assertSecurityException(() -> controller.removeCustomerPayment(null, null, paymentId));
        Assert.assertNotNull(customerPaymentService.readCustomerPaymentById(paymentId),
                "Another customer was able to delete the owner's saved payment");

        setActiveCustomer(owner);
        controller.removeCustomerPayment(null, null, paymentId);
        Assert.assertNull(customerPaymentService.readCustomerPaymentById(paymentId),
                "The owner was not able to delete their own saved payment");
    }

    @Test
    @Transactional
    public void makeDefaultCustomerPaymentRefusesAnotherCustomersPayment() {
        Customer owner = saveCustomer(OWNER_ID, "paymentOwner");
        Customer other = saveCustomer(OTHER_ID, "paymentOther");
        Long paymentId = savePayment(owner, "token-default").getId();
        BroadleafManageCustomerPaymentsController controller = paymentsController();

        setActiveCustomer(other);
        assertSecurityException(() -> controller.makeDefaultCustomerPayment(null, null, paymentId));
        Assert.assertFalse(customerPaymentService.readCustomerPaymentById(paymentId).isDefault(),
                "Another customer was able to change the owner's default saved payment");

        setActiveCustomer(owner);
        controller.makeDefaultCustomerPayment(null, null, paymentId);
        Assert.assertTrue(customerPaymentService.readCustomerPaymentById(paymentId).isDefault(),
                "The owner was not able to change their own default saved payment");
    }

    private void assertSecurityException(Runnable call) {
        try {
            call.run();
            Assert.fail("Expected a SecurityException");
        } catch (SecurityException e) {
            // expected
        }
    }

    private Customer saveCustomer(Long id, String username) {
        Customer customer = customerService.createCustomerFromId(id);
        customer.setUsername(username + id);
        customer.setEmailAddress(username + id + "@example.com");
        return customerService.saveCustomer(customer);
    }

    private CustomerPhone savePhone(Customer customer, String number, String name) {
        Phone phone = new PhoneImpl();
        phone.setPhoneNumber(number);
        CustomerPhone customerPhone = customerPhoneService.create();
        customerPhone.setCustomer(customer);
        customerPhone.setPhone(phone);
        customerPhone.setPhoneName(name);
        return customerPhoneService.saveCustomerPhone(customerPhone);
    }

    private CustomerPayment savePayment(Customer customer, String token) {
        CustomerPayment payment = customerPaymentService.create();
        payment.setCustomer(customer);
        payment.setPaymentToken(token);
        payment.setIsDefault(false);
        // billing address is optional; the default instance has an empty one that would fail to persist
        payment.setBillingAddress(null);
        return customerPaymentService.saveCustomerPayment(payment);
    }

    private MockHttpServletRequest requestFor(Customer customer) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(CustomerStateRequestProcessor.getCustomerRequestAttributeName(), customer);
        return request;
    }

    private void setActiveCustomer(Customer customer) {
        BroadleafRequestContext context = new BroadleafRequestContext();
        MockHttpServletRequest request = requestFor(customer);
        context.setRequest(request);
        context.setWebRequest(new ServletWebRequest(request));
        BroadleafRequestContext.setBroadleafRequestContext(context);
    }

    private BroadleafManageCustomerPaymentsController paymentsController() {
        BroadleafManageCustomerPaymentsController controller = new BroadleafManageCustomerPaymentsController();
        ReflectionTestUtils.setField(controller, "customerPaymentService", customerPaymentService);
        ReflectionTestUtils.setField(controller, "validateCustomerOwnedData", true);
        return controller;
    }
}
