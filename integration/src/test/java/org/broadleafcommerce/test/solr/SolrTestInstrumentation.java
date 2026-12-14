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
package org.broadleafcommerce.test.solr;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.instrument.InstrumentationSavingAgent;

import net.bytebuddy.agent.ByteBuddyAgent;

/**
 * Installs the Spring instrumentation agent into the running JVM, so that Broadleaf's load-time weaving works without
 * a {@code -javaagent} option. Must run before the Spring context loads any entity class.
 */
public final class SolrTestInstrumentation {

    private static final Log LOG = LogFactory.getLog(SolrTestInstrumentation.class);

    private SolrTestInstrumentation() {
    }

    public static synchronized void install() {
        if (InstrumentationSavingAgent.getInstrumentation() == null) {
            InstrumentationSavingAgent.agentmain(null, ByteBuddyAgent.install());
            LOG.info("Installed the Spring instrumentation agent for load-time weaving");
        }
    }
}
