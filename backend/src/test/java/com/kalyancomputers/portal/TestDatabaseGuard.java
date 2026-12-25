package com.kalyancomputers.portal;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;

/** Stops the test run before Flyway or any test can touch a database other than kalyan_portal_test. */
class TestDatabaseGuard implements BeanPostProcessor {

    static final String TEST_DATABASE = "kalyan_portal_test";

    @Override
    public Object postProcessAfterInitialization(Object bean, String name) {
        if (bean instanceof DataSource dataSource) {
            try (Connection connection = dataSource.getConnection()) {
                if (!TEST_DATABASE.equals(connection.getCatalog())) {
                    throw new IllegalStateException("Tests may only use " + TEST_DATABASE);
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Cannot connect to " + TEST_DATABASE, e);
            }
        }
        return bean;
    }
}
