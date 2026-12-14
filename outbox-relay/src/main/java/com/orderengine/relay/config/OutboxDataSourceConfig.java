package com.orderengine.relay.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

@Configuration
public class OutboxDataSourceConfig {

    @Value("${outbox.db.host}")
    private String host;

    @Value("${outbox.db.port}")
    private int port;

    @Value("${outbox.db.username}")
    private String username;

    @Value("${outbox.db.password}")
    private String password;

    private DataSource buildPool(String dbName) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(String.format("jdbc:postgresql://%s:%d/%s", host, port, dbName));
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("outbox-" + dbName + "-pool");
        config.setMaximumPoolSize(3);
        config.setMinimumIdle(1);
        return new HikariDataSource(config);
    }

    @Bean(name = "ordersDataSource")
    public DataSource ordersDataSource() {
        return buildPool("orders_db");
    }

    @Bean(name = "inventoryDataSource")
    public DataSource inventoryDataSource() {
        return buildPool("inventory_db");
    }

    @Bean(name = "paymentsDataSource")
    public DataSource paymentsDataSource() {
        return buildPool("payments_db");
    }

    @Bean(name = "ordersJdbc")
    public NamedParameterJdbcTemplate ordersJdbc(@Qualifier("ordersDataSource") DataSource ds) {
        return new NamedParameterJdbcTemplate(ds);
    }

    @Bean(name = "inventoryJdbc")
    public NamedParameterJdbcTemplate inventoryJdbc(@Qualifier("inventoryDataSource") DataSource ds) {
        return new NamedParameterJdbcTemplate(ds);
    }

    @Bean(name = "paymentsJdbc")
    public NamedParameterJdbcTemplate paymentsJdbc(@Qualifier("paymentsDataSource") DataSource ds) {
        return new NamedParameterJdbcTemplate(ds);
    }

    @Bean(name = "ordersTx")
    public TransactionTemplate ordersTx(@Qualifier("ordersDataSource") DataSource ds) {
        return new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    @Bean(name = "inventoryTx")
    public TransactionTemplate inventoryTx(@Qualifier("inventoryDataSource") DataSource ds) {
        return new TransactionTemplate(new DataSourceTransactionManager(ds));
    }

    @Bean(name = "paymentsTx")
    public TransactionTemplate paymentsTx(@Qualifier("paymentsDataSource") DataSource ds) {
        return new TransactionTemplate(new DataSourceTransactionManager(ds));
    }
}