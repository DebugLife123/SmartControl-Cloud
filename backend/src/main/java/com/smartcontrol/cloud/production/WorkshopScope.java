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
        SELECT o.*, w.name AS workshop, t.name AS team
        FROM production_order o JOIN workshop w ON w.id=o.workshop_id JOIN team t ON t.id=o.team_id
        JOIN user_authorized_team uat ON uat.team_id=o.team_id
        WHERE uat.username=?
        """;
    private final JdbcTemplate db;
    private final OrganizationScope organization;
    WorkshopScope(JdbcTemplate db, OrganizationScope organization) { this.db = db; this.organization = organization; }
    public void role(String actor, String role) { organization.role(actor, role); }
    void operationRole(String actor,String role,boolean review){
        if(review)organization.requireEitherRole(actor,"QUALITY","SUPERVISOR");
        else if("OPERATOR".equals(role))organization.requireEitherRole(actor,"OPERATOR","TEAM_LEAD");
        else organization.role(actor,role);
    }
    void workshop(String actor, long workshop) { organization.workshop(actor, workshop); }
    void team(String actor, long team) { organization.team(actor, team); }
    Map<String,Object> order(String actor, String code) { return one(db.queryForList(ORDERS + " AND o.code=?", actor, code)); }
    public static Map<String,Object> one(List<Map<String,Object>> rows) {
        return rows.stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND));
    }
}
