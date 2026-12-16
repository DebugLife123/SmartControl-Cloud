package com.smartcontrol.cloud.knowledge;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
class ManualLibrary {
    record Chunk(String manualId,String version,String section,String title,String modelCode,String alarmCode,String body) {}
    private final VectorDatabase store;
    private final KnowledgeModels models;
    private final List<Chunk> manual;
    private volatile boolean indexed;
    ManualLibrary(VectorDatabase store, KnowledgeModels models, ObjectMapper json) throws IOException {
        this.store=store;
        this.models=models;
        try(var in=new ClassPathResource("knowledge/manuals.json").getInputStream()) {
            manual=json.readValue(in,new TypeReference<List<Chunk>>(){});
        }
    }
    boolean covers(String model,String alarm) {
        return manual.stream().anyMatch(c->c.modelCode().equals(model)&&c.alarmCode().equals(alarm));
    }
    synchronized void ensureIndex() {
        if(indexed) return;
        for (Chunk c:manual) {
            boolean exists=store.jdbc().queryForObject("""
                SELECT EXISTS(SELECT 1 FROM manual_chunk WHERE manual_id=? AND version=? AND section=? AND title=? AND model_code=? AND alarm_code=? AND body=? AND embedding_model=?)
                """,Boolean.class,c.manualId(),c.version(),c.section(),c.title(),c.modelCode(),c.alarmCode(),c.body(),models.embeddingModel());
            if(exists) continue;
            String vector=vector(models.embed(c.title()+"。"+c.body()));
            store.jdbc().update("""
                INSERT INTO manual_chunk VALUES (?,?,?,?,?,?,?,?,cast(? as public.vector))
                ON CONFLICT(manual_id,version,section) DO UPDATE SET title=excluded.title,model_code=excluded.model_code,
                alarm_code=excluded.alarm_code,body=excluded.body,embedding_model=excluded.embedding_model,embedding=excluded.embedding
                """,c.manualId(),c.version(),c.section(),c.title(),c.modelCode(),c.alarmCode(),c.body(),models.embeddingModel(),vector);
        }
        indexed=true;
    }
    List<Chunk> candidates(String model,String alarm,String question) {
        ensureIndex();
        return store.jdbc().query("""
                SELECT manual_id,version,section,title,model_code,alarm_code,body FROM manual_chunk
                WHERE model_code=? AND alarm_code=? AND embedding_model=?
                ORDER BY embedding OPERATOR(public.<=>) cast(? as public.vector) LIMIT 3
                """,(r,n)->new Chunk(r.getString(1),r.getString(2),r.getString(3),r.getString(4),r.getString(5),r.getString(6),r.getString(7)),
                model,alarm,models.embeddingModel(),vector(models.embed(question)));
    }
    private static String vector(float[] values) {
        if(values.length==0) throw new IllegalStateException("Empty embedding vector");
        return Arrays.toString(values);
    }
}
