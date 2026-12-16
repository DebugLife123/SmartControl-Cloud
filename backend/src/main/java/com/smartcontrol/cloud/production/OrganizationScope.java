package com.smartcontrol.cloud.production;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Component
public class OrganizationScope {
    private final JdbcTemplate db;
    OrganizationScope(JdbcTemplate db) { this.db = db; }

    public void role(String actor, String role) {
        if (!db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_role ur JOIN app_user u ON u.username=ur.username WHERE u.username=? AND u.enabled AND ur.role_code=?)", Boolean.class, actor, role))
            throw new ResponseStatusException(FORBIDDEN);
    }
    public void requireEitherRole(String actor,String primary,String alternate){
        if(!db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_role r JOIN app_user u USING(username) WHERE r.username=? AND u.enabled AND r.role_code IN (?,?))",Boolean.class,actor,primary,alternate))
            throw new ResponseStatusException(FORBIDDEN);
    }
    public void workshop(String actor, long workshop) {
        if (!db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM user_authorized_team uat JOIN team t ON t.id=uat.team_id WHERE uat.username=? AND t.workshop_id=?)
            """, Boolean.class, actor, workshop)) throw new ResponseStatusException(NOT_FOUND);
    }
    public void team(String actor, long team) {
        if (!db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_authorized_team WHERE username=? AND team_id=?)", Boolean.class, actor, team))
            throw new ResponseStatusException(NOT_FOUND);
    }
    public void factory(String actor, long factory) {
        if (!db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM user_factory WHERE username=? AND factory_id=?)
            """, Boolean.class, actor, factory)) throw new ResponseStatusException(NOT_FOUND);
    }
    public List<Map<String,Object>> teams(String actor) {
        return db.queryForList("""
            SELECT DISTINCT t.id,t.name,t.workshop_id,w.name AS workshop,w.factory_id,f.name AS factory
            FROM user_authorized_team uat JOIN team t ON t.id=uat.team_id JOIN workshop w ON w.id=t.workshop_id JOIN factory f ON f.id=w.factory_id
            WHERE uat.username=? ORDER BY t.id
            """, actor);
    }
}
