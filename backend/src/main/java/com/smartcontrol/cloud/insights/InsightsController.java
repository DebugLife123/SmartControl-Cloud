package com.smartcontrol.cloud.insights;

import com.alibaba.excel.EasyExcel;
import com.smartcontrol.cloud.production.OrganizationScope;
import java.io.ByteArrayOutputStream;
import java.security.Principal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/insights")
class InsightsController {
    private final ReportService reports;
    private final DailyReports daily;
    private final OrganizationScope scope;
    private final JdbcTemplate db;
    InsightsController(ReportService reports,DailyReports daily,OrganizationScope scope,JdbcTemplate db){this.reports=reports;this.daily=daily;this.scope=scope;this.db=db;}
    @GetMapping public InsightQuery.Result summary(Principal actor,@ModelAttribute InsightQuery.Filter filter){return reports.load(actor.getName(),filter);}
    @GetMapping("/daily") List<Map<String,Object>> daily(Principal actor,@RequestParam LocalDate day){return daily.list(actor.getName(),day);}
    @PostMapping("/daily") List<Map<String,Object>> generate(Principal actor,@RequestParam long team,@RequestParam LocalDate day){
        scope.role(actor.getName(),"SUPERVISOR");scope.team(actor.getName(),team);daily.generate(team,day);return daily(actor,day);
    }
    @GetMapping("/export") ResponseEntity<byte[]> export(Principal actor,@ModelAttribute InsightQuery.Filter filter){
        String user=actor.getName();InsightQuery.Result result;
        try{result=reports.load(user,filter);}catch(org.springframework.web.server.ResponseStatusException rejected){
            db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,'EXPORT_DENIED',?,?)",user,filter.toString(),Integer.toString(rejected.getStatusCode().value()));throw rejected;
        }var bytes=new ByteArrayOutputStream();
        try(var writer=EasyExcel.write(bytes).build()){
            sheet(writer,0,"批次质量",result.quality(),"day,batch,inspected,first_passed,first_rate,final_passed,final_rate,defective,defect_rate,reworked","业务日,批次,已检,初检合格,首次合格率%,最终合格,最终合格率%,最终不良,不良率%,复检板数");
            sheet(writer,1,"缺陷分布",result.defects(),"code,occurrences","缺陷码,发生次数");
            sheet(writer,2,"设备维修",result.maintenance(),"alarms,closed,open_tickets,mean_close_seconds","告警数,已关闭,未关闭,平均关闭秒数");
        }
        db.update("INSERT INTO audit_event(actor,event_type,target,detail) VALUES (?,'EXPORT',?,?)",user,filter.toString(),"teams="+scope.teams(user).stream().map(t->t.get("id")).toList()+"; rows="+(result.quality().size()+result.defects().size()+result.maintenance().size()));
        return ResponseEntity.ok().header("Content-Disposition","attachment; filename=operations-"+(filter.day()==null?"all":filter.day())+".xlsx").contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")).body(bytes.toByteArray());
    }
    private void sheet(com.alibaba.excel.ExcelWriter writer,int index,String name,List<Map<String,Object>> rows,String keys,String labels){
        var columns=List.of(keys.split(","));var header=Arrays.stream(labels.split(",")).map(List::of).toList();
        writer.write(rows.stream().map(row->columns.stream().map(row::get).toList()).toList(),EasyExcel.writerSheet(index,name).head(header).build());
    }
}
