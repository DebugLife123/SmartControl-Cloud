package com.smartcontrol.cloud;

import com.smartcontrol.cloud.production.OrganizationScope;
import java.security.Principal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/admin")
class OrganizationController {
    record User(String username,String displayName,String password,String role,Long teamId,Long factoryId,Boolean enabled) {}
    record Grant(String role,Long teamId,Long factoryId) {}
    private final JdbcTemplate db; private final OrganizationScope scope; private final PasswordEncoder encoder;
    OrganizationController(JdbcTemplate db,OrganizationScope scope,PasswordEncoder encoder){this.db=db;this.scope=scope;this.encoder=encoder;}
    // Include a target only if its whole effective scope is contained in the administrator's scope.
    private static final String USERS="""
        SELECT u.username,u.display_name,u.enabled,
        (SELECT group_concat(role_code ORDER BY role_code separator ', ') FROM user_role WHERE username=u.username) AS roles,
        (SELECT group_concat(t.name ORDER BY t.id separator ', ') FROM user_authorized_team v JOIN team t ON t.id=v.team_id WHERE v.username=u.username) AS teams
        FROM app_user u WHERE EXISTS(SELECT 1 FROM user_authorized_team v WHERE v.username=u.username)
        AND NOT EXISTS(SELECT team_id FROM user_authorized_team WHERE username=u.username EXCEPT SELECT team_id FROM user_authorized_team WHERE username=?)
        """;
    @GetMapping("/teams") List<Map<String,Object>> teams(Principal actor){scope.role(actor.getName(),"ADMIN");return scope.teams(actor.getName());}
    @GetMapping("/users") List<Map<String,Object>> users(Principal actor){scope.role(actor.getName(),"ADMIN");return db.queryForList(USERS+" ORDER BY u.username",actor.getName());}
    private void audit(String actor,String action,String target,String detail){db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,?,?,?)",actor,action,target,detail);}
    private void grant(String actor,String target,Grant g){
        if((g.teamId()==null)==(g.factoryId()==null)||!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM app_role WHERE code=?)",Boolean.class,g.role())))throw new ResponseStatusException(BAD_REQUEST);
        if(g.teamId()!=null){scope.team(actor,g.teamId());com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO user_team VALUES (?,?)",target,g.teamId());}
        else{scope.factory(actor,g.factoryId());com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO user_factory VALUES (?,?)",target,g.factoryId());}
        com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO user_role VALUES (?,?)",target,g.role());
        audit(actor,"GRANT",target,g.toString());
    }
    private void editable(String actor,String target){
        scope.role(actor,"ADMIN");if(actor.equals(target))throw new ResponseStatusException(FORBIDDEN);
        if(db.queryForList(USERS+" AND u.username=?",actor,target).isEmpty())throw new ResponseStatusException(NOT_FOUND);
        // A team administrator must never mutate another administrator's account.
        if(db.queryForObject("SELECT EXISTS(SELECT 1 FROM user_role WHERE username=? AND role_code='ADMIN')",Boolean.class,target))throw new ResponseStatusException(FORBIDDEN);
    }
    @PostMapping("/users") @Transactional Map<String,Object> create(Principal actor,@RequestBody User u){
        scope.role(actor.getName(),"ADMIN");
        if(u.username()==null||!u.username().matches("[a-z][a-z0-9._-]{2,31}")||u.password()==null||u.password().length()<8||u.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72||u.displayName()==null||u.displayName().isBlank())throw new ResponseStatusException(BAD_REQUEST);
        if(com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO app_user(username,password_hash,display_name,enabled) VALUES (?,?,?,?)",u.username(),encoder.encode(u.password()),u.displayName(),!Boolean.FALSE.equals(u.enabled()))!=1)throw new ResponseStatusException(CONFLICT);
        grant(actor.getName(),u.username(),new Grant(u.role(),u.teamId(),u.factoryId()));
        return Map.of("username",u.username());
    }
    @PostMapping("/users/{username}/grants") @Transactional Map<String,Object> addGrant(Principal actor,@PathVariable String username,@RequestBody Grant g){editable(actor.getName(),username);grant(actor.getName(),username,g);return Map.of("username",username);}
    @PostMapping("/users/{username}/enabled") @Transactional Map<String,Object> enabled(Principal actor,@PathVariable String username,@RequestParam boolean value){
        editable(actor.getName(),username);db.update("UPDATE app_user SET enabled=? WHERE username=?",value,username);audit(actor.getName(),"SET_ENABLED",username,String.valueOf(value));return Map.of("enabled",value);
    }
}
