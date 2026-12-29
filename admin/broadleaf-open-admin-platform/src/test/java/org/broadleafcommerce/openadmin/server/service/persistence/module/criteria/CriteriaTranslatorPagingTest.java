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
package org.broadleafcommerce.openadmin.server.service.persistence.module.criteria;

import org.broadleafcommerce.common.util.DialectHelper;
import org.broadleafcommerce.openadmin.server.dao.DynamicEntityDao;
import org.broadleafcommerce.openadmin.server.security.remote.SecurityVerifier;
import org.broadleafcommerce.openadmin.server.security.service.RowLevelSecurityService;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.engine.jdbc.connections.spi.ConnectionProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.Serializable;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Id;
import jakarta.persistence.TypedQuery;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Captures the paging SQL that {@link CriteriaTranslatorImpl} produces for a dialect. No database is needed: the JDBC
 * connection is a stub that records the SQL and returns no rows.
 */
public class CriteriaTranslatorPagingTest {

    @Entity(name = "PagedThing")
    public static class PagedThing implements Serializable {
        @Id
        public Long id;
        public String name;
    }

    private static final String ORACLE = "org.broadleafcommerce.common.dialect.BroadleafOracleDialect";
    private static final String MYSQL = "org.hibernate.dialect.MySQLDialect";
    private static final String SELECT = " pt1_0.id,pt1_0.name from PagedThing pt1_0 order by pt1_0.id";

    private final List<String> preparedSql = new ArrayList<>();
    private SessionFactory sessionFactory;

    @SuppressWarnings("unchecked")
    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (p, m, a) -> {
            if (m.getDeclaringClass() == Object.class) {
                return switch (m.getName()) {
                    case "hashCode" -> System.identityHashCode(p);
                    case "equals" -> p == a[0];
                    default -> type.getSimpleName() + " stub";
                };
            }
            Object result = handler.invoke(p, m, a);
            if (result != null) {
                return result;
            }
            Class<?> r = m.getReturnType();
            if (r == boolean.class) {
                return false;
            }
            return r == int.class ? (Object) 0 : r == long.class ? (Object) 0L : null;
        });
    }

    private void boot(String dialect, String databaseName, String majorVersion) {
        Connection connection = stub(Connection.class, (p, m, a) -> {
            if (m.getName().equals("prepareStatement")) {
                preparedSql.add((String) a[0]);
                return stub(PreparedStatement.class, (p2, m2, a2) ->
                        m2.getName().equals("executeQuery") ? stub(ResultSet.class, (p3, m3, a3) -> null) : null);
            }
            return null;
        });
        ConnectionProvider provider = stub(ConnectionProvider.class,
                (p, m, a) -> m.getName().equals("getConnection") ? connection : null);
        Configuration configuration = new Configuration().addAnnotatedClass(PagedThing.class);
        configuration.getProperties().put("hibernate.connection.provider_class", provider);
        configuration.setProperty("hibernate.dialect", dialect);
        configuration.setProperty("hibernate.boot.allow_jdbc_metadata_access", "false");
        configuration.setProperty("jakarta.persistence.database-product-name", databaseName);
        configuration.setProperty("jakarta.persistence.database-major-version", majorVersion);
        sessionFactory = configuration.buildSessionFactory();
    }

    @AfterEach
    public void close() {
        sessionFactory.close();
    }

    private String sqlFor(Integer firstResult, Integer maxResults) {
        try (EntityManager em = sessionFactory.createEntityManager()) {
            DynamicEntityDao dao = stub(DynamicEntityDao.class, (p, m, a) -> switch (m.getName()) {
                case "getStandardEntityManager" -> em;
                case "getIdMetadata" -> Map.of("name", "id", "type",
                        sessionFactory.unwrap(org.hibernate.engine.spi.SessionFactoryImplementor.class)
                                .getMappingMetamodel().getEntityDescriptor(PagedThing.class).getIdentifierType());
                default -> null;
            });
            CriteriaTranslatorImpl translator = new CriteriaTranslatorImpl() {
                @Override
                protected Class<Serializable> determineRoot(DynamicEntityDao d, Class<Serializable> c, List<FilterMapping> f) {
                    return c;
                }
            };
            translator.rowSecurityService = stub(RowLevelSecurityService.class, (p, m, a) -> null);
            translator.adminSecurityService = stub(SecurityVerifier.class, (p, m, a) -> null);
            translator.dialectHelper = new DialectHelper();
            TypedQuery<Serializable> query = translator.translateQuery(
                    dao, PagedThing.class.getName(), new ArrayList<>(), firstResult, maxResults);
            query.getResultList();
        }
        assertEquals(1, preparedSql.size());
        return preparedSql.get(0);
    }

    @Test
    public void oracleFirstPageHasNoOffset() {
        boot(ORACLE, "Oracle", "19");
        assertEquals("select /*+ FIRST_ROWS(50) */" + SELECT + " fetch first ? rows only", sqlFor(0, 50));
    }

    @Test
    public void oracleLaterPagesHintTheRowsUpToTheEndOfThePage() {
        boot(ORACLE, "Oracle", "19");
        assertEquals("select /*+ FIRST_ROWS(150) */" + SELECT + " offset ? rows fetch first ? rows only", sqlFor(100, 50));
    }

    @Test
    public void oracleWithoutPagingHasNoHint() {
        boot(ORACLE, "Oracle", "19");
        assertEquals("select" + SELECT, sqlFor(0, null));
    }

    @Test
    public void otherDialectsHaveNoHint() {
        boot(MYSQL, "MySQL", "8");
        assertEquals("select" + SELECT + " limit ?", sqlFor(0, 50));
        preparedSql.clear();
        assertEquals("select" + SELECT + " limit ?,?", sqlFor(100, 50));
    }

}
