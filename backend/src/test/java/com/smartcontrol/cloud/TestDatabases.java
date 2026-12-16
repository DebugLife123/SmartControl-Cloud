package com.smartcontrol.cloud;
import org.springframework.test.context.DynamicPropertyRegistry;

public final class TestDatabases {
    static String url(String schema){return "jdbc:mysql://127.0.0.1:"+System.getenv().getOrDefault("MYSQL_TEST_PORT","53307")+"/"+schema+"?createDatabaseIfNotExist=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true";}
    public static void configure(DynamicPropertyRegistry p,String schema){
        p.add("spring.datasource.url",()->url(schema));p.add("spring.datasource.username",()->"root");
        p.add("spring.datasource.password",()->System.getenv("MYSQL_TEST_PASSWORD"));p.add("vector.schema",()->schema);
    }
}
