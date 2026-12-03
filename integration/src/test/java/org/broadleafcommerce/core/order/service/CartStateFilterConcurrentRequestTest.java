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
package org.broadleafcommerce.core.order.service;

import org.broadleafcommerce.common.money.Money;
import org.broadleafcommerce.common.web.BroadleafRequestContext;
import org.broadleafcommerce.core.catalog.domain.Product;
import org.broadleafcommerce.core.offer.dao.OfferCodeDao;
import org.broadleafcommerce.core.offer.dao.OfferDao;
import org.broadleafcommerce.core.offer.service.CreateOfferUtility;
import org.broadleafcommerce.core.offer.service.OfferService;
import org.broadleafcommerce.core.offer.service.type.OfferDiscountType;
import org.broadleafcommerce.core.offer.service.type.OfferType;
import org.broadleafcommerce.core.order.domain.DiscreteOrderItem;
import org.broadleafcommerce.core.order.domain.Order;
import org.broadleafcommerce.core.order.domain.OrderItem;
import org.broadleafcommerce.core.order.service.call.OrderItemRequestDTO;
import org.broadleafcommerce.core.web.order.CartState;
import org.broadleafcommerce.core.web.order.security.CartStateFilter;
import org.broadleafcommerce.core.web.order.security.CartStateRequestProcessor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

import jakarta.annotation.Resource;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.ServletException;

/**
 * Two storefront requests on the same cart: request 2 loads the cart, waits in {@link CartStateFilter} for the order
 * lock while request 1 changes the cart and commits, then continues. Each case passes only if the filter reloads the
 * order after acquiring the lock.
 */
public class CartStateFilterConcurrentRequestTest extends OrderBaseTest {

    @Resource(name = "blTransactionManager")
    protected JpaTransactionManager transactionManager;

    @Resource(name = "blOfferDao")
    protected OfferDao offerDao;

    @Resource(name = "blOfferCodeDao")
    protected OfferCodeDao offerCodeDao;

    @Resource(name = "blOfferService")
    protected OfferService offerService;

    /**
     * Request 1 removes item A while request 2 adds item B at the same price. Without the reload, Hibernate compares
     * request 2's subtotal with its stale snapshot, sees no change and keeps request 1's 0.00.
     */
    @Test(groups = "testCartStateFilterConcurrentRequests")
    public void testSamePriceItemSwap() throws Exception {
        Order setup = setUpCartWithActiveSku();
        Long orderId = setup.getId();
        Long itemA = setup.getOrderItems().get(0).getId();
        Product productB = addTestProduct("Swap Product B", "Swap");

        runConcurrently(orderId, false,
                cart -> orderService.removeItem(orderId, itemA, true),
                cart -> orderService.addItem(orderId, item(productB), true));

        CartSnapshot cart = readCart(orderId);
        Assert.assertEquals(cart.quantities, Map.of(productB.getId(), 1));
        assertAmount(cart.subTotal, "44.99");
    }

    /**
     * Request 1 adds item C while request 2 applies a 10% promo code to the cart it loaded with its items, which then
     * misses item C when the order is priced.
     */
    @Test(groups = "testCartStateFilterConcurrentRequests")
    public void testPromoCodeAppliedWhileItemAdded() throws Exception {
        Order setup = setUpCartWithActiveSku();
        Long orderId = setup.getId();
        Product productC = addTestProduct("Promo Product C", "Promo");
        String code = "CONCURRENT10-" + orderId;
        new CreateOfferUtility(offerDao, offerCodeDao, offerService).createOfferCode(code, "Concurrent 10% off " + code,
                OfferType.ORDER, OfferDiscountType.PERCENT_OFF, 10, null, true, true, 10, null);

        runConcurrently(orderId, true,
                cart -> orderService.addItem(orderId, item(productC), true),
                cart -> orderService.addOfferCode(cart, offerService.lookupOfferCodeByCode(code), true));

        CartSnapshot cart = readCart(orderId);
        Assert.assertEquals(cart.quantities.size(), 2);
        assertAmount(cart.subTotal, "89.98");
        assertAmount(cart.orderDiscount, "9.00");
    }

    /**
     * Request 1 adds item B while request 2 adds item C to the cart it loaded with its items. Without the reload,
     * request 2 fails because its fulfillment group items are out of sync and item C is lost.
     */
    @Test(groups = "testCartStateFilterConcurrentRequests")
    public void testConcurrentAddsToCart() throws Exception {
        Order setup = setUpCartWithActiveSku();
        Long orderId = setup.getId();
        Long productA = ((DiscreteOrderItem) setup.getOrderItems().get(0)).getProduct().getId();
        Product productB = addTestProduct("Add Product B", "Add");
        Product productC = addTestProduct("Add Product C", "Add");

        runConcurrently(orderId, true,
                cart -> orderService.addItem(orderId, item(productB), true),
                cart -> orderService.addItem(orderId, item(productC), true));

        CartSnapshot cart = readCart(orderId);
        Assert.assertEquals(cart.quantities, Map.of(productA, 1, productB.getId(), 1, productC.getId(), 1));
        assertAmount(cart.subTotal, "134.97");
    }

    /**
     * Runs request 2 through {@link CartStateFilter}; request 1 runs and commits while request 2 waits for the lock.
     * {@code itemsLoadedBeforeLock} simulates code that reads the cart items before the lock, such as a locale or
     * price list switch, or a cart merge at login.
     */
    protected void runConcurrently(Long orderId, boolean itemsLoadedBeforeLock, CartOperation request1,
            CartOperation request2) throws Exception {
        Request second = new Request();
        CartStateFilter filter = new TestCartStateFilter(orderId, itemsLoadedBeforeLock, second, request1);
        MockHttpServletRequest httpRequest = new MockHttpServletRequest("POST", "/cart/update");
        MockHttpServletResponse httpResponse = new MockHttpServletResponse();
        BroadleafRequestContext context = BroadleafRequestContext.getBroadleafRequestContext();
        WebRequest previous = context.getWebRequest();
        context.setWebRequest(new ServletWebRequest(httpRequest, httpResponse));
        try {
            second.runAndClose(() -> {
                filter.doFilterInternalUnlessIgnored(httpRequest, httpResponse, (req, res) -> {
                    try {
                        request2.apply(CartState.getCart());
                    } catch (Exception e) {
                        throw new ServletException(e);
                    }
                });
                return null;
            });
        } finally {
            context.setWebRequest(previous);
        }
    }

    protected CartSnapshot readCart(Long orderId) throws Exception {
        return new Request().runAndClose(() -> {
            Order order = orderService.findOrderById(orderId);
            CartSnapshot cart = new CartSnapshot();
            for (OrderItem item : order.getOrderItems()) {
                cart.quantities.merge(((DiscreteOrderItem) item).getProduct().getId(), item.getQuantity(), Integer::sum);
            }
            cart.subTotal = order.getSubTotal();
            cart.orderDiscount = order.getOrderAdjustmentsValue();
            return cart;
        });
    }

    protected void assertAmount(Money actual, String expected) {
        Assert.assertEquals(actual.getAmount().setScale(2, RoundingMode.HALF_EVEN), new BigDecimal(expected));
    }

    protected OrderItemRequestDTO item(Product product) {
        return new OrderItemRequestDTO(product.getId(), product.getDefaultSku().getId(), product.getCategory().getId(), 1);
    }

    protected static class CartSnapshot {
        protected final Map<Long, Integer> quantities = new HashMap<>();
        protected Money subTotal;
        protected Money orderDiscount;
    }

    @FunctionalInterface
    protected interface CartOperation {
        Object apply(Order cart) throws Exception;
    }

    @FunctionalInterface
    protected interface Work<T> {
        T get() throws Exception;
    }

    /**
     * A storefront request with its own EntityManager, bound to the thread only while the request runs.
     */
    protected class Request {

        protected final EntityManagerFactory emf = transactionManager.getEntityManagerFactory();
        protected final EntityManager em = emf.createEntityManager();

        protected <T> T run(Work<T> work) throws Exception {
            TransactionSynchronizationManager.bindResource(emf, new EntityManagerHolder(em));
            try {
                return work.get();
            } finally {
                TransactionSynchronizationManager.unbindResource(emf);
            }
        }

        protected <T> T runAndClose(Work<T> work) throws Exception {
            try {
                return run(work);
            } finally {
                EntityManagerFactoryUtils.closeEntityManager(em);
            }
        }
    }

    /**
     * Loads the cart like {@link CartStateRequestProcessor} and runs request 1 while request 2 waits for the lock.
     */
    protected class TestCartStateFilter extends CartStateFilter {

        public TestCartStateFilter(Long orderId, boolean itemsLoadedBeforeLock, Request waiting, CartOperation request1) {
            OrderService service = CartStateFilterConcurrentRequestTest.this.orderService;
            this.orderService = service;
            this.cartStateProcessor = new CartStateRequestProcessor() {
                @Override
                public void process(WebRequest request) {
                    Order cart = service.findOrderById(orderId);
                    if (itemsLoadedBeforeLock) {
                        cart.getOrderItems().size();
                    }
                    CartState.setCart(cart);
                }
            };
            this.orderLockManager = new OrderLockManager() {
                @Override
                public Object acquireLock(Order order) {
                    BroadleafRequestContext context = BroadleafRequestContext.getBroadleafRequestContext();
                    WebRequest waitingRequest = context.getWebRequest();
                    context.setWebRequest(new ServletWebRequest(new MockHttpServletRequest("POST", "/cart/add")));
                    TransactionSynchronizationManager.unbindResource(waiting.emf);
                    try {
                        new Request().runAndClose(() -> request1.apply(service.findOrderById(orderId)));
                    } catch (Exception e) {
                        throw new IllegalStateException("Request 1 failed", e);
                    } finally {
                        TransactionSynchronizationManager.bindResource(waiting.emf, new EntityManagerHolder(waiting.em));
                        context.setWebRequest(waitingRequest);
                    }
                    return order;
                }

                @Override
                public Object acquireLockIfAvailable(Order order) {
                    return acquireLock(order);
                }

                @Override
                public void releaseLock(Object lockObject) {
                }

                @Override
                public boolean isActive() {
                    return true;
                }
            };
        }
    }
}
