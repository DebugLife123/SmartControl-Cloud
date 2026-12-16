package com.smartcontrol.cloud.insights;

import com.smartcontrol.cloud.production.OrganizationScope;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

/** All consumers share these projections, including Excel and the persisted team/day snapshots. */
@Service
public class InsightQuery {
    public record Filter(LocalDate day, Long workshop, String operation, String batch) {
        public Filter {
            operation = operation==null || operation.isBlank()?"ALL":operation;
            if(!operation.matches("[A-Z0-9_-]{1,64}") || (batch!=null && batch.length()>64))
                throw new ResponseStatusException(BAD_REQUEST,"筛选条件无效");
        }
    }
    public record Result(List<Map<String,Object>> quality,List<Map<String,Object>> defects,List<Map<String,Object>> maintenance) {}
    private final NamedParameterJdbcTemplate sql;
    private final OrganizationScope scope;
    public InsightQuery(NamedParameterJdbcTemplate sql, OrganizationScope scope){this.sql=sql;this.scope=scope;}
    public List<Long> teams(String actor,Filter f){
        boolean qualityOnly=scopeRole(actor,"QUALITY") && !scopeRole(actor,"SUPERVISOR")
                && !scopeRole(actor,"ADMIN") && !scopeRole(actor,"PLANT_MANAGER");
        if(qualityOnly && !"ALL".equals(f.operation()) && !sql.getJdbcTemplate().queryForObject(
                "SELECT EXISTS(SELECT 1 FROM route_operation WHERE code=? AND role_code='QUALITY')",Boolean.class,f.operation()))
            throw new ResponseStatusException(FORBIDDEN,"无权按该工序筛选报表");
        if(f.workshop()!=null) scope.workshop(actor,f.workshop());
        return scope.teams(actor).stream().filter(t->f.workshop()==null || f.workshop()==((Number)t.get("workshop_id")).longValue())
                .map(t->((Number)t.get("id")).longValue()).sorted().toList();
    }
    private boolean scopeRole(String actor,String role){
        return Boolean.TRUE.equals(sql.getJdbcTemplate().queryForObject(
                "SELECT EXISTS(SELECT 1 FROM user_role WHERE username=? AND role_code=?)",Boolean.class,actor,role));
    }
    Result query(List<Long> teams,Filter f){
        if(teams.isEmpty())return new Result(List.of(),List.of(),List.of());
        var args=new MapSqlParameterSource("teams",teams).addValue("op",f.operation()).addValue("day",f.day()).addValue("batch",f.batch());
        String where=" WHERE u.team_id IN (:teams) AND u.operation=:op"+(f.day()==null?"":" AND u.business_day=:day")+(f.batch()==null?"":" AND u.batch=:batch");
        var quality=sql.queryForList("""
            SELECT cast(u.business_day as char) AS day,u.batch,count(*) inspected,count(CASE WHEN first_pass THEN 1 END) first_passed,
              round(100.0*avg(first_pass),2) first_rate,count(CASE WHEN final_pass THEN 1 END) final_passed,
              round(100.0*avg(final_pass),2) final_rate,count(CASE WHEN NOT final_pass THEN 1 END) defective,
              round(100.0*avg((NOT final_pass)),2) defect_rate,count(CASE WHEN retested THEN 1 END) reworked
            FROM quality_units u
            """+where+" GROUP BY u.business_day,u.batch ORDER BY u.business_day DESC,u.batch LIMIT 1001",args);
        if(quality.size()>1000)throw new ResponseStatusException(UNPROCESSABLE_ENTITY,"请缩小范围，单次最多1000行");
        var defects=sql.queryForList("""
            SELECT coalesce(e.defect_code,'LEGACY') AS code,count(*) AS occurrences FROM quality_units u
            JOIN quality_events e ON e.sn=u.sn AND e.team_id=u.team_id AND e.workshop_id=u.workshop_id AND e.batch=u.batch
              AND date(e.recorded_at + interval 8 hour)=u.business_day
              AND NOT e.passed AND (u.operation='ALL' OR u.operation=e.operation)
            """+where+" GROUP BY e.defect_code ORDER BY occurrences DESC,code",args);
        // Equipment is independent of product causation: only day and organization apply.
        var maintenance=sql.queryForList("""
            SELECT count(*) alarms,count(CASE WHEN t.state='CLOSED' THEN 1 END) closed,
            count(CASE WHEN t.state<>'CLOSED' THEN 1 END) open_tickets,
            round(avg(case when t.state='CLOSED' then timestampdiff(microsecond,h.created_at,t.closed_at)/1000000.0 end),1) mean_close_seconds
            FROM device_alarm a JOIN device d ON d.id=a.device_id LEFT JOIN repair_ticket t ON t.alarm_id=a.id
            LEFT JOIN (SELECT ticket_id,recorded_at AS created_at FROM repair_history WHERE version=0) h ON h.ticket_id=t.id
            WHERE d.team_id IN (:teams)
            """+(f.day()==null?"":" AND date(a.opened_at + interval 8 hour)=:day"),args);
        return new Result(quality,defects,maintenance);
    }
}
