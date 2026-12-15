package com.smartcontrol.cloud.insights;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CacheTest {
    @Test void grantChangesChangeKeyAndOutageFallsBack(){
        var db=mock(InsightQuery.class);var redis=mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String,String> ops=mock(ValueOperations.class);when(redis.opsForValue()).thenReturn(ops);
        var cache=new ReportService(db,redis,new ObjectMapper(),true);var f=new InsightQuery.Filter(null,null,null,null);
        var a=List.of(11L);var b=List.of(21L);
        var sample=new InsightQuery.Result(List.of(Map.of("batch","A")),List.of(),List.of());var empty=new InsightQuery.Result(List.of(),List.of(),List.of());
        when(db.teams("a",f)).thenReturn(a,b);when(db.teams("b",f)).thenReturn(b);when(db.query(a,f)).thenReturn(sample);when(db.query(b,f)).thenReturn(empty);
        var store=new HashMap<String,String>();when(ops.get(anyString())).thenAnswer(x->store.get(x.getArgument(0,String.class)));
        doAnswer(x->{store.put(x.getArgument(0),x.getArgument(1));return null;}).when(ops).set(anyString(),anyString(),any(java.time.Duration.class));
        assertEquals(sample,cache.load("a",f));assertEquals(empty,cache.load("a",f));assertEquals(empty,cache.load("a",f));assertEquals(empty,cache.load("b",f));assertEquals(3,store.size());
        when(ops.get(anyString())).thenThrow(new IllegalStateException("offline"));assertEquals(empty,cache.load("b",f));verify(db,times(4)).query(b,f);
    }
}
