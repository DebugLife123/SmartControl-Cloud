package com.smartcontrol.cloud;

import com.smartcontrol.cloud.production.OrganizationScope;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/admin")
class OrganizationController {
    record User(String username,String displayName,String password,String role,Long teamId,Long factoryId,Boolean enabled) {}
    private final JdbcTemplate db; private final OrganizationScope scope; private final org.springframework.security.crypto.password.PasswordEncoder encoder;
    OrganizationController(JdbcTemplate db,OrganizationScope scope,org.springframework.security.crypto.password.PasswordEncoder encoder){this.db=db;this.scope=scope;this.encoder=encoder;}
    @GetMapping("/teams") List<Map<String,Object>> teams(Principal actor){scope.role(actor.getName(),"ADMIN");return db.queryForList("SELECT t.id,t.name,t.workshop_id,w.name AS workshop,w.factory_id,f.name AS factory FROM team t JOIN workshop w ON w.id=t.workshop_id JOIN factory f ON f.id=w.factory_id ORDER BY t.id");}
    @GetMapping("/users") List<Map<String,Object>> users(Principal actor){scope.role(actor.getName(),"ADMIN");return db.queryForList("SELECT u.username,u.display_name,u.enabled,array_agg(DISTINCT r.code) FILTER(WHERE r.code IS NOT NULL) AS roles,array_agg(DISTINCT t.name) FILTER(WHERE t.name IS NOT NULL) AS teams FROM app_user u LEFT JOIN user_role ur ON ur.username=u.username LEFT JOIN app_role r ON r.code=ur.role_code LEFT JOIN user_team ut ON ut.username=u.username LEFT JOIN team t ON t.id=ut.team_id GROUP BY u.username ORDER BY u.username");}
    @PostMapping("/users") @Transactional Map<String,Object> create(Principal actor,@RequestBody User form){
        scope.role(actor.getName(),"ADMIN");
        if(form.username()==null||!form.username().matches("[a-z][a-z0-9._-]{2,31}")||form.password()==null||form.password().length()<8||form.displayName()==null||form.displayName().isBlank()||form.role()==null)throw new ResponseStatusException(BAD_REQUEST);
        if(form.teamId()!=null)scope.team(actor.getName(),form.teamId()); else if(form.factoryId()!=null)scope.factory(actor.getName(),form.factoryId()); else throw new ResponseStatusException(BAD_REQUEST);
        if(!db.queryForObject("SELECT EXISTS(SELECT FROM app_role WHERE code=?)",Boolean.class,form.role()))throw new ResponseStatusException(BAD_REQUEST);
        int added=db.update("INSERT INTO app_user(username,password_hash,display_name,enabled) VALUES (?,?,?,?) ON CONFLICT DO NOTHING",form.username(),encoder.encode(form.password()),form.displayName(),form.enabled()==null||form.enabled());
        if(added!=1)throw new ResponseStatusException(CONFLICT);
        db.update("INSERT INTO user_role VALUES (?,?)",form.username(),form.role());
        if(form.teamId()!=null)db.update("INSERT INTO user_team VALUES (?,?)",form.username(),form.teamId());else db.update("INSERT INTO user_factory VALUES (?,?)",form.username(),form.factoryId());
        db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,?,?,?)",actor.getName(),"CREATE_USER",form.username(),form.role());
        return db.queryForMap("SELECT username,display_name,enabled FROM app_user WHERE username=?",form.username());
    }
    @PostMapping("/users/{username}/enabled") @Transactional Map<String,Object> enabled(Principal actor,@PathVariable String username,@RequestParam boolean value){
        scope.role(actor.getName(),"ADMIN");if(actor.getName().equals(username))throw new ResponseStatusException(BAD_REQUEST);
        if(db.update("UPDATE app_user SET enabled=? WHERE username=?",value,username)!=1)throw new ResponseStatusException(NOT_FOUND);
        db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,?,?,?)",actor.getName(),"SET_USER_ENABLED",username,String.valueOf(value));
        return db.queryForMap("SELECT username,display_name,enabled FROM app_user WHERE username=?",username);
    }
}
