package com.smartcontrol.cloud.insights;

import com.smartcontrol.cloud.production.OrganizationScope;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** Finite Chinese intent grammar. Neither question text nor model output is ever SQL. */
@RestController @RequestMapping("/api/insights/ask")
class NaturalReport {
    record Question(String question,LocalDate day,Long workshop) {}
    private final JdbcTemplate audit; private final OrganizationScope scope;
    private final String url,user,password,file;
    NaturalReport(JdbcTemplate db,OrganizationScope scope,@Value("${report.url:${spring.datasource.url}}") String url,
            @Value("${report.user:scc_report_login}")String user,@Value("${report.password:}")String password,@Value("${report.password-file:}")String file){
        this.audit=db;this.scope=scope;this.url=url;this.user=user;this.password=password;this.file=file;
    }
    @PostMapping Map<String,Object> ask(Principal actor,@RequestBody Question input){
        String id="UNSUPPORTED",name=actor.getName();
        try{
            if(input.workshop()!=null)scope.workshop(name,input.workshop());
            String q=Objects.toString(input.question(),"").strip();
            if(!q.matches("(?:查询|查看)?(?:今日|昨天|指定日期)?(?:批次)?(?:首次合格率|最终合格率|不良数)[？?]?"))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"仅支持首次合格率、最终合格率、不良数");
            LocalDate today=LocalDate.now(ZoneId.of("Asia/Shanghai"));LocalDate day=q.contains("昨天")?today.minusDays(1):q.contains("今日")||input.day()==null?today:input.day();
            String metric;
            if(q.contains("首次")){id="FIRST_YIELD";metric="round(100.0*avg(first_pass),2)";}
            else if(q.contains("最终")){id="FINAL_YIELD";metric="round(100.0*avg(final_pass),2)";}
            else{id="DEFECTIVE";metric="count(CASE WHEN NOT final_pass THEN 1 END)";}
            String sql="SELECT batch,"+metric+" FROM `authorized_quality` WHERE username=? AND operation='ALL' AND business_day=?"+(input.workshop()==null?"":" AND workshop_id=?")+" GROUP BY batch ORDER BY batch LIMIT 101";
            String key=file.isBlank()?password:Files.readString(Path.of(file)).strip();
            if(key.isBlank())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"未配置只读连接");
            List<Map<String,Object>> rows=new ArrayList<>();
            try(var c=DriverManager.getConnection(url,user,key)){
                c.setReadOnly(true);c.setAutoCommit(false);
                try(var init=c.createStatement()){init.execute("SET SESSION max_execution_time=1500,lock_wait_timeout=2");}
                try(var ps=c.prepareStatement(sql)){ps.setString(1,name);ps.setObject(2,day);if(input.workshop()!=null)ps.setLong(3,input.workshop());
                    try(var rs=ps.executeQuery()){while(rs.next()){if(rows.size()==100)throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"结果超限");rows.add(Map.of("batch",rs.getString(1),"value",rs.getBigDecimal(2)));}}}
                c.commit();
            }
            log(name,id,"OK rows="+rows.size()+" day="+day+" workshop="+input.workshop());
            return Map.of("template",id,"day",day,"scope",input.workshop()==null?"全部授权班组":input.workshop(),"source","authorized_quality","rows",rows);
        }catch(ResponseStatusException e){log(name,id,"REJECTED "+e.getStatusCode().value());throw e;}
        catch(Exception e){log(name,id,"UNAVAILABLE");throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"只读查询未完成");}
    }
    private void log(String actor,String id,String detail){audit.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,'REPORT_INTENT',?,?)",actor,id,detail);}
}
