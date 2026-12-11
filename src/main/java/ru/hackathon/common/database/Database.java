package ru.hackathon.common.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.common.config.AppConfig;

import javax.sql.DataSource;

public final class Database implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(Database.class);

    private final HikariDataSource dataSource;

    public Database(AppConfig config) {

        HikariConfig hikariConfig = new HikariConfig();

        hikariConfig.setJdbcUrl(config.get("db.url"));
        hikariConfig.setUsername(config.get("db.username"));
        hikariConfig.setPassword(config.get("db.password"));

        hikariConfig.setMaximumPoolSize(
                config.getInt("db.pool.max-size")
        );

        hikariConfig.setMinimumIdle(
                config.getInt("db.pool.min-idle")
        );

        hikariConfig.setConnectionTimeout(
                config.getLong("db.pool.connection-timeout")
        );

        hikariConfig.setPoolName("FriendsConnectionPool");

        dataSource = new HikariDataSource(hikariConfig);

        try {
            migrate();
        } catch (RuntimeException e) {
            dataSource.close();
            throw e;
        }

        log.info("Database initialized successfully");
    }

    private void migrate() {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();
    }

    public DataSource getDataSource() {
        return dataSource;
    }

    @Override
    public void close() {
        dataSource.close();
        log.info("Database connection pool closed");
    }
}
