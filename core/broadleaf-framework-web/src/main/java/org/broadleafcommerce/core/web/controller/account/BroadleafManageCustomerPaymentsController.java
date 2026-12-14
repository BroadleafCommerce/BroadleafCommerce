/*-
 * #%L
 * BroadleafCommerce Framework Web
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
package org.broadleafcommerce.core.web.controller.account;

import org.apache.commons.lang3.StringUtils;
import org.broadleafcommerce.common.web.controller.BroadleafAbstractController;
import org.broadleafcommerce.core.web.checkout.model.PaymentInfoForm;
import org.broadleafcommerce.core.web.controller.account.validator.AccountPaymentInfoFormValidator;
import org.broadleafcommerce.core.web.payment.service.SavedPaymentService;
import org.broadleafcommerce.core.web.service.InitBinderService;
import org.broadleafcommerce.profile.core.domain.Customer;
import org.broadleafcommerce.profile.core.domain.CustomerPayment;
import org.broadleafcommerce.profile.core.service.AddressService;
import org.broadleafcommerce.profile.core.service.CustomerAddressService;
import org.broadleafcommerce.profile.core.service.CustomerPaymentService;
import org.broadleafcommerce.profile.web.core.CustomerState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.ServletRequestDataBinder;
import org.springframework.web.bind.annotation.InitBinder;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

/**
 * This is the page controller for adding, updating, and deleting a customer's saved payments.
 *
 * @author Chris Kittrell (ckittrell)
 * @author Jacob Mitash
 */
public class BroadleafManageCustomerPaymentsController extends BroadleafAbstractController {

    protected static String customerPaymentView = "account/manageCustomerPayments";
    protected static String customerPaymentRedirect = "redirect:/account/payments";

    @Value("${validate.customer.owned.data:true}")
    protected boolean validateCustomerOwnedData;

    @Resource(name = "blSavedPaymentService")
    protected SavedPaymentService savedPaymentService;

    @Resource(name = "blCustomerPaymentService")
    protected CustomerPaymentService customerPaymentService;

    @Resource(name = "blCustomerAddressService")
    protected CustomerAddressService customerAddressService;

    @Resource(name = "blAccountPaymentInfoFormValidator")
    protected AccountPaymentInfoFormValidator paymentInfoFormValidator;

    @Resource(name = "blAddressService")
    protected AddressService addressService;

    @Resource(name = "blInitBinderService")
    protected InitBinderService initBinderService;

    public String viewCustomerPayments(HttpServletRequest request, Model model, PaymentInfoForm paymentInfoForm) {
        Customer customer = CustomerState.getCustomer();

        if (customer == null) {
            throw new SecurityException("Customer is not found but tried to access account page");
        }

        return getCustomerPaymentView();
    }

    public String addCustomerPayment(
            HttpServletRequest request,
            Model model,
            PaymentInfoForm paymentInfoForm,
            BindingResult bindingResult
    ) {
        Customer customer = CustomerState.getCustomer();

        addressService.populateAddressISOCountrySub(paymentInfoForm.getAddress());
        paymentInfoFormValidator.validate(paymentInfoForm, bindingResult);

        if (!bindingResult.hasErrors()) {
            if ((paymentInfoForm.getAddress().getPhonePrimary() != null)
                    && (StringUtils.isEmpty(paymentInfoForm.getAddress().getPhonePrimary().getPhoneNumber()))) {
                paymentInfoForm.getAddress().setPhonePrimary(null);
            }
            if ((paymentInfoForm.getAddress().getPhoneSecondary() != null)
                    && (StringUtils.isEmpty(paymentInfoForm.getAddress().getPhoneSecondary().getPhoneNumber()))) {
                paymentInfoForm.getAddress().setPhoneSecondary(null);
            }
            if ((paymentInfoForm.getAddress().getPhoneFax() != null)
                    && (StringUtils.isEmpty(paymentInfoForm.getAddress().getPhoneFax().getPhoneNumber()))) {
                paymentInfoForm.getAddress().setPhoneFax(null);
            }

            savedPaymentService.addSavedPayment(customer, paymentInfoForm);

            return getCustomerPaymentRedirect();
        }

        return getCustomerPaymentView();
    }

    public String makeDefaultCustomerPayment(HttpServletRequest request, Model model, Long customerPaymentId) {
        CustomerPayment customerPayment = customerPaymentService.readCustomerPaymentById(customerPaymentId);

        if (customerPayment == null) {
            throw new IllegalArgumentException("Requested customer payment does not exist.");
        }
        validateCustomerOwnedData(customerPayment);

        customerPaymentService.setAsDefaultPayment(customerPayment);

        return getCustomerPaymentView();
    }

    public String removeCustomerPayment(HttpServletRequest request, Model model, Long customerPaymentId) {
        CustomerPayment customerPayment = customerPaymentService.readCustomerPaymentById(customerPaymentId);

        // we don't care if the payment is null on a remove
        if (customerPayment != null) {
            validateCustomerOwnedData(customerPayment);
            customerPaymentService.deleteCustomerPaymentById(customerPaymentId);
        }

        return getCustomerPaymentView();
    }

    public String getCustomerPaymentView() {
        return customerPaymentView;
    }

    public String getCustomerPaymentRedirect() {
        return customerPaymentRedirect;
    }

    @InitBinder
    protected void initBinder(HttpServletRequest request, ServletRequestDataBinder binder) throws Exception {
        initBinderService.configAddressInitBinder(binder);
    }

    /**
     * Throws a {@link SecurityException} if the given saved payment does not belong to the active customer, so that
     * one customer cannot change or remove another customer's saved payments by id. Controlled by
     * {@code validate.customer.owned.data} (default true), like the address and order history controllers.
     *
     * @param customerPayment the saved payment read by the request-supplied id
     */
    protected void validateCustomerOwnedData(CustomerPayment customerPayment) {
        if (validateCustomerOwnedData) {
            Customer activeCustomer = CustomerState.getCustomer();
            Customer owner = customerPayment.getCustomer();
            boolean owned = activeCustomer != null
                    && owner != null
                    && activeCustomer.getId() != null
                    && activeCustomer.getId().equals(owner.getId());
            if (!owned) {
                throw new SecurityException("The active customer does not own the object that they are trying to view, edit, or remove.");
            }
        }
    }

}
