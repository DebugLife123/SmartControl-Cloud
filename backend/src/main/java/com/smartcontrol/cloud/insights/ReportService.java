package com.smartcontrol.cloud.insights;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
class ReportService {
    private final InsightQuery reports;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final boolean enabled;
    ReportService(InsightQuery reports,StringRedisTemplate redis,ObjectMapper json,@Value("${insights.cache.enabled:false}")boolean enabled){
        this.reports=reports;this.redis=redis;this.json=json;this.enabled=enabled;
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public InsightQuery.Result load(String actor,InsightQuery.Filter filter){
        var teams=reports.teams(actor,filter);
        // Resolve grants before every lookup, including a cache hit. Start the TTL before the query.
        String key;
        try{key="insights:v1:"+java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                java.security.MessageDigest.getInstance("SHA-256").digest(json.writeValueAsBytes(java.util.List.of(actor,teams,filter))));}
        catch(Exception invalid){throw new IllegalStateException("Cannot encode report scope",invalid);}
        long deadline=System.nanoTime()+Duration.ofSeconds(4).toNanos();
        if(enabled){
            try{String cached=redis.opsForValue().get(key);if(cached!=null)return json.readValue(cached,InsightQuery.Result.class);}
            catch(Exception unavailable){return reports.query(teams,filter);}
        }
        var result=reports.query(teams,filter);
        if(enabled){try{long ttl=(deadline-System.nanoTime())/1_000_000;String data=json.writeValueAsString(result);
            if(ttl>0 && data.length()<250000)redis.opsForValue().set(key,data,Duration.ofMillis(ttl));
        }catch(Exception unavailable){/* A failed cache write does not undo a successful read. */}}
        return result;
    }
}
