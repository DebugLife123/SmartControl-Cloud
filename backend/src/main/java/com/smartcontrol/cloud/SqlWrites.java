package com.smartcontrol.cloud;

import java.sql.Statement;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

public final class SqlWrites {
    private SqlWrites() {}
    public static int claim(JdbcTemplate db,String sql,Object... args) {
        try { return db.update(sql,args); } catch (DuplicateKeyException duplicate) { return 0; }
    }
    public static long insert(JdbcTemplate db,String sql,Object... args) {
        var keys=new GeneratedKeyHolder();
        db.update(c->{var s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<args.length;i++)s.setObject(i+1,args[i]);return s;},keys);
        return java.util.Objects.requireNonNull(keys.getKey()).longValue();
    }
}
