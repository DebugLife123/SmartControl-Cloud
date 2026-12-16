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
    private final JdbcTemplate db; private final PasswordEncoder encoder; private final String password;
    DemoAccounts(JdbcTemplate db,PasswordEncoder encoder,@Value("${smartcontrol.demo-password}") String password){this.db=db;this.encoder=encoder;this.password=password;}
    @Override @Transactional public void run(ApplicationArguments args){
        if(password.isBlank()) return;
        create("quality.a","A车间质检员","QUALITY",new int[]{1},null,null);
        create("quality.b","B车间质检员","QUALITY",new int[]{2},null,null);
        create("planner.a","A车间计划员","PLANNER",new int[]{1},null,null);
        create("repair.a","A车间维修员","REPAIR",new int[]{1},null,null);
        create("supervisor.a","A车间主管","SUPERVISOR",new int[]{1},null,null);
        create("admin","平台管理员","ADMIN",new int[]{1,2},new long[]{1},null);
        create("plant.manager","工厂负责人","PLANT_MANAGER",new int[0],new long[]{1},null);
        create("lead.a","A班组长","TEAM_LEAD",new int[0],null,new long[]{11});
        create("operator.a","A班组操作员","OPERATOR",new int[0],null,new long[]{11});
    }
    private void create(String username,String name,String role,int[] workshops,long[] factories,long[] teams){
        int inserted=com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO app_user(username,password_hash,display_name,enabled) VALUES (?,?,?,true)",username,encoder.encode(password),name);
        if(inserted==0)return;
        db.update("INSERT INTO user_role VALUES (?,?)",username,role);
        for(int w:workshops)db.update("INSERT INTO user_workshop VALUES (?,?)",username,w);
        if(factories!=null)for(long f:factories)db.update("INSERT INTO user_factory VALUES (?,?)",username,f);
        if(teams!=null)for(long t:teams)db.update("INSERT INTO user_team VALUES (?,?)",username,t);
    }
}
