package com.smartcontrol.cloud.knowledge;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;

/** Never register this datasource as the business datasource or enlist it in business transactions. */
@Component
class VectorDatabase {
    private final DriverManagerDataSource source;
    private final String schema;
    private JdbcTemplate jdbc;

    VectorDatabase(@Value("${vector.url}") String url,@Value("${vector.username}") String user,
                   @Value("${vector.password}") String password,@Value("${vector.schema}") String schema) {
        if(!schema.matches("[a-z][a-z0-9_]{0,62}")) throw new IllegalArgumentException("Invalid vector schema");
        this.schema=schema;source=new DriverManagerDataSource(url,user,password);
        var props=new java.util.Properties();props.setProperty("currentSchema",schema);source.setConnectionProperties(props);
    }
    synchronized JdbcTemplate jdbc() {
        if(jdbc==null){Flyway.configure().dataSource(source).schemas(schema).defaultSchema(schema).locations("classpath:db/vector").load().migrate();
            jdbc=new JdbcTemplate(source);}
        return jdbc;
    }
}
