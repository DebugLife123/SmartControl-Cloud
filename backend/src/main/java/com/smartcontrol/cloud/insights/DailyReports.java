package com.smartcontrol.cloud.insights;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcontrol.cloud.production.OrganizationScope;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
class DailyReports {
    private final InsightQuery reports;
    private final JdbcTemplate db;
    private final TransactionTemplate tx;
    private final ObjectMapper json;
    DailyReports(InsightQuery reports,JdbcTemplate db,TransactionTemplate tx,ObjectMapper json){this.reports=reports;this.db=db;this.tx=tx;this.json=json;}
    @Scheduled(cron="${insights.daily.cron:0 10 0 * * *}",zone="Asia/Shanghai")
    public void schedule(){var day=LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1);for(long team:db.queryForList("SELECT id FROM team",Long.class)){try{generate(team,day);}catch(RuntimeException failed){org.slf4j.LoggerFactory.getLogger(DailyReports.class).warn("Daily snapshot failed for team {} on {}",team,day);}}}
    void generate(long team,LocalDate day){
        try{tx.executeWithoutResult(status->{
            var result=reports.query(List.of(team),new InsightQuery.Filter(day,null,null,null));
            String payload=json.valueToTree(result).toString();
            db.update("""
                INSERT INTO daily_report(team_id,business_day,kind,status,payload) VALUES (?,?,'OPERATIONS','READY',?::jsonb)
                ON CONFLICT(team_id,business_day,kind) DO UPDATE SET payload=excluded.payload, version=daily_report.version+1,
                generated_at=now() WHERE daily_report.payload IS DISTINCT FROM excluded.payload
                """,team,day,payload);
            db.update("INSERT INTO report_run(team_id,business_day,status) VALUES (?,?,'READY')",team,day);
        });}catch(RuntimeException failure){db.update("INSERT INTO report_run(team_id,business_day,status,detail) VALUES (?,?,'FAILED',?)",team,day,failure.getClass().getSimpleName());throw failure;}
    }
    List<Map<String,Object>> list(String actor,LocalDate day){return db.queryForList("""
        SELECT t.name AS team,r.business_day,r.version,r.generated_at,r.status,r.payload::text AS snapshot FROM daily_report r
        JOIN team t ON r.team_id=t.id JOIN user_authorized_team g ON g.team_id=t.id WHERE g.username=? AND r.business_day=? ORDER BY t.id
        """,actor,day);}
}
