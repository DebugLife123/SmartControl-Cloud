package com.smartcontrol.cloud.production;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Component
public class WorkshopScope {
    static final String ORDERS = """
        SELECT o.*, w.name AS workshop FROM production_order o
        JOIN workshop w ON w.id=o.workshop_id JOIN user_workshop uw ON uw.workshop_id=w.id
        WHERE uw.username=?
        """;
    private final JdbcTemplate db;
    WorkshopScope(JdbcTemplate db) { this.db = db; }
    public void role(String actor, String role) {
        if (!db.queryForObject("SELECT EXISTS(SELECT FROM user_role WHERE username=? AND role_code=?)", Boolean.class, actor, role))
            throw new ResponseStatusException(FORBIDDEN);
    }
    void workshop(String actor, long workshop) {
        if (!db.queryForObject("SELECT EXISTS(SELECT FROM user_workshop WHERE username=? AND workshop_id=?)", Boolean.class, actor, workshop))
            throw new ResponseStatusException(NOT_FOUND);
    }
    Map<String,Object> order(String actor, String code) {
        return one(db.queryForList(ORDERS + " AND o.code=?", actor, code));
    }
    public static Map<String,Object> one(List<Map<String,Object>> rows) {
        return rows.stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }
}
