package com.smartcontrol.cloud;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class DemoAccounts implements ApplicationRunner {
    private final JdbcTemplate db;
    private final PasswordEncoder encoder;
    private final String password;

    DemoAccounts(JdbcTemplate db, PasswordEncoder encoder, @Value("${smartcontrol.demo-password}") String password) {
        this.db = db;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.isBlank()) return;
        create("quality.a", "A车间质检员", "QUALITY", 1);
        create("quality.b", "B车间质检员", "QUALITY", 2);
        create("planner.a", "A车间计划员", "PLANNER", 1);
        create("repair.a", "A车间维修员", "REPAIR", 1);
        create("supervisor.a", "A车间主管", "SUPERVISOR", 1);
        create("admin", "平台管理员", "ADMIN", 1, 2);
    }

    private void create(String username, String name, String role, int... workshops) {
        int inserted = db.update("INSERT INTO app_user VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                username, encoder.encode(password), name);
        if (inserted == 0) return;
        db.update("INSERT INTO user_role VALUES (?, ?)", username, role);
        for (int workshop : workshops) db.update("INSERT INTO user_workshop VALUES (?, ?)", username, workshop);
    }
}
