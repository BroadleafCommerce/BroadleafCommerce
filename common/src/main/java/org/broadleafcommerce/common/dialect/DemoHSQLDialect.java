/*-
 * #%L
 * BroadleafCommerce Common Libraries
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
package org.broadleafcommerce.common.dialect;

import org.hibernate.dialect.HSQLDialect;

/**
 * A HSQL DB dialect for the demo. Hibernate's {@link HSQLDialect} already skips the constraint drop phase, cascades
 * table drops and places {@code if exists} before the table name, so this class keeps no overrides. It is retained
 * so that existing {@code hibernate.dialect} configurations continue to work.
 *
 * @author Jeff Fischer
 */
public class DemoHSQLDialect extends HSQLDialect {
}
