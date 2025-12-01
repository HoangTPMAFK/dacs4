package org.example.web_server;

import com.zaxxer.hikari.HikariDataSource;
import io.ebean.Database;
import io.ebean.DatabaseFactory;
import io.ebean.config.DatabaseConfig;
import org.example.web_server.configuration.Configuration;
import org.example.web_server.configuration.ConfigurationManager;
import org.example.web_server.core.ServerListenerThread;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public class HttpServer {

    private final static Logger logger = LoggerFactory.getLogger(HttpServer.class);

    public static void main(String[] args) {
        logger.info("Server starting...");

        ConfigurationManager.getInstance().loadConfigurationFile("src/main/resources/http.json");
        Configuration conf = ConfigurationManager.getInstance().getCurrentConfiguration();

        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl("jdbc:mysql://localhost:3306/blog_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
        dataSource.setUsername("root");
        dataSource.setPassword("mysql1234@123");
        dataSource.setDriverClassName("com.mysql.cj.jdbc.Driver");

        // Cấu hình Ebean
        DatabaseConfig dbConfig = new DatabaseConfig();
        dbConfig.setName("default");
        dbConfig.addPackage("org.example.web_server.model");
        dbConfig.setDataSource(dataSource);

        dbConfig.setDdlGenerate(false);
        dbConfig.setDdlRun(false);
        dbConfig.setRegister(true);

        Database db = DatabaseFactory.create(dbConfig);
        logger.info("✅ Database connected!");

        logger.info("Using port: " + conf.getPort());
        logger.info("Using webroot: " + conf.getWebroot());

        try {
            ServerListenerThread serverListenerThread = new ServerListenerThread(conf.getPort(), conf.getWebroot());
            serverListenerThread.start();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
