package com.smartcontrol.cloud.production;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.CONFLICT;

@Component
class CommandReceipts {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    CommandReceipts(JdbcTemplate db, ObjectMapper json) { this.db = db; this.json = json; }

    // The unique insert waits for a competing transaction. A failure rolls back the claim with the work.
    @Transactional(propagation = Propagation.MANDATORY)
    public JsonNode once(String actor, String action, UUID key, Object input, Supplier<?> work) {
        String payload = json.valueToTree(input).toString();
        int claimed = com.smartcontrol.cloud.SqlWrites.claim(db,"INSERT INTO command_receipt VALUES (?,?,?,cast(? as json),NULL)",
                actor, action, key.toString(), payload);
        if (claimed == 0) {
            var stored = db.queryForList("SELECT cast(result as char) FROM command_receipt WHERE actor=? AND action=? AND request_id=? AND payload=cast(? as json)",
                    String.class, actor, action, key.toString(), payload);
            if (stored.isEmpty()) throw new ResponseStatusException(CONFLICT, "请求号已用于其他内容");
            try { return json.readTree(stored.get(0)); }
            catch (JsonProcessingException ex) { throw new IllegalStateException(ex); }
        }
        JsonNode result = json.valueToTree(work.get());
        db.update("UPDATE command_receipt SET result=cast(? as json) WHERE actor=? AND action=? AND request_id=?",
                result.toString(), actor, action, key.toString());
        return result;
    }
}
