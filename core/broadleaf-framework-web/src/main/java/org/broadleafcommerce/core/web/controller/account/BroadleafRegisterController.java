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
import org.broadleafcommerce.common.exception.ServiceException;
import org.broadleafcommerce.common.util.UrlUtil;
import org.broadleafcommerce.common.web.controller.BroadleafAbstractController;
import org.broadleafcommerce.core.order.domain.NullOrderImpl;
import org.broadleafcommerce.core.order.domain.Order;
import org.broadleafcommerce.core.order.service.OrderService;
import org.broadleafcommerce.core.pricing.service.exception.PricingException;
import org.broadleafcommerce.core.web.order.CartState;
import org.broadleafcommerce.profile.core.domain.Customer;
import org.broadleafcommerce.profile.core.service.CustomerService;
import org.broadleafcommerce.profile.web.controller.validator.RegisterCustomerValidator;
import org.broadleafcommerce.profile.web.core.form.RegisterCustomerForm;
import org.broadleafcommerce.profile.web.core.service.login.LoginService;
import org.broadleafcommerce.profile.web.core.service.register.RegistrationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The controller responsible for registering a customer.
 * <p>
 * Uses a component registered with the name blCustomerValidator to perform validation of the
 * submitted customer.
 * <p>
 * Uses the property "useEmailForLogin" to determine if the username should be defaulted to the
 * email address if no username is supplied.
 *
 * @author apazzolini
 * @author bpolster
 */
public class BroadleafRegisterController extends BroadleafAbstractController {

    protected static String registerSuccessView = "ajaxredirect:";
    protected static String registerView = "authentication/register";
    @Value("${use.email.for.site.login:true}")
    protected boolean useEmailForLogin;
    @Resource(name = "blRegistrationService")
    protected RegistrationService registrationService;

    @Resource(name = "blCustomerService")
    protected CustomerService customerService;

    @Resource(name = "blRegisterCustomerValidator")
    protected RegisterCustomerValidator registerCustomerValidator;

    @Resource(name = "blLoginService")
    protected LoginService loginService;

    @Resource(name = "blOrderService")
    protected OrderService orderService;

    public String register(
            RegisterCustomerForm registerCustomerForm,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model
    ) {
        registrationService.addRedirectUrlToForm(registerCustomerForm);

        return getRegisterView();
    }

    public String processRegister(
            RegisterCustomerForm registerCustomerForm,
            BindingResult errors,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model
    ) throws ServiceException, PricingException {

        if (useEmailForLogin) {
            Customer customer = registerCustomerForm.getCustomer();
            customer.setUsername(customer.getEmailAddress());
        }

        registerCustomerValidator.validate(registerCustomerForm, errors, useEmailForLogin);
        if (!errors.hasErrors()) {
            Customer newCustomer = customerService.registerCustomer(
                    registerCustomerForm.getCustomer(),
                    registerCustomerForm.getPassword(),
                    registerCustomerForm.getPasswordConfirm()
            );
            assert (newCustomer != null);

            // The next line needs to use the customer from the input form and not the customer returned after registration
            // so that we still have the unencoded password for use by the authentication mechanism.
            loginService.loginCustomer(registerCustomerForm.getCustomer());

            // Need to ensure that the Cart on CartState is owned by the newly registered customer.
            Order cart = CartState.getCart();
            if (cart != null && !(cart instanceof NullOrderImpl) && cart.getEmailAddress() == null) {
                cart.setEmailAddress(newCustomer.getEmailAddress());
                orderService.save(cart, false);
            }

            String redirectUrl = registerCustomerForm.getRedirectUrl();
            // only follow a redirectUrl that stays on this site (QA#5532)
            if (StringUtils.isNotBlank(redirectUrl) && !UrlUtil.isLocalRedirectUrl(redirectUrl)) {
                redirectUrl = null;
            }
            return StringUtils.isBlank(redirectUrl) ? getRegisterSuccessView() : "redirect:" + redirectUrl;
        } else {
            //Initially Customer was read from the db and is "attached to session",
            //later CustomerStateFilter does order "unlock", where it starts transaction,
            //and so on transaction commit session is flashed and changes to customer is persisted.
            //For this case we need to detach customer from session. QA#4356
            customerService.detachCustomer(registerCustomerForm.getCustomer());
            return getRegisterView();
        }
    }

    public RegisterCustomerForm initCustomerRegistrationForm() {
        return registrationService.initCustomerRegistrationForm();
    }

    /**
     * Keeps request parameters from setting the registering customer's id or account state (for example
     * {@code customer.id}), which would otherwise let a registration overwrite an existing customer. Subclasses
     * inherit this binder configuration; one that sets its own disallowed fields should add to them, not replace them.
     *
     * @see RegisterCustomerForm#DISALLOWED_CUSTOMER_FIELDS
     */
    @InitBinder
    public void initRegistrationBinder(WebDataBinder binder) {
        RegisterCustomerForm.disallowProtectedCustomerFields(binder);
    }

    public boolean isUseEmailForLogin() {
        return useEmailForLogin;
    }

    public void setUseEmailForLogin(boolean useEmailForLogin) {
        this.useEmailForLogin = useEmailForLogin;
    }

    /**
     * Returns the view that will be returned from this controller when the
     * registration is successful.   The success view should be a redirect (e.g. start with "redirect:" since
     * this will cause the entire SpringSecurity pipeline to be fulfilled.
     * <p>
     * By default, returns "redirect:/"
     *
     * @return the register success view
     */
    public String getRegisterSuccessView() {
        return registerSuccessView;
    }

    /**
     * Returns the view that will be used to display the registration page.
     * <p>
     * By default, returns "/register"
     *
     * @return the register view
     */
    public String getRegisterView() {
        return registerView;
    }

}
