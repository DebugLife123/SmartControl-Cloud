package com.smartcontrol.cloud.insights;

import java.security.Principal;
import org.springframework.transaction.annotation.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/insights")
class InsightsController {
    private final InsightQuery reports;
    InsightsController(InsightQuery reports){this.reports=reports;}
    @GetMapping @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public InsightQuery.Result summary(Principal actor,@ModelAttribute InsightQuery.Filter filter){return reports.query(reports.teams(actor.getName(),filter),filter);}
}
