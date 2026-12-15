package com.smartcontrol.cloud;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface CatalogMapper {
    record Account(String username, String passwordHash, String displayName) {}
    record Workshop(long id, String name) {}
    record Device(long id, String code, String name, long workshopId, String workshop, String station) {}

    @Select("SELECT username, password_hash, display_name FROM app_user WHERE username=#{username}")
    Account account(String username);

    @Select("SELECT r.name FROM user_role ur JOIN app_role r ON r.code=ur.role_code WHERE ur.username=#{username} ORDER BY r.code")
    List<String> roles(String username);

    @Select("SELECT w.id,w.name FROM workshop w JOIN user_workshop uw ON uw.workshop_id=w.id WHERE uw.username=#{username} ORDER BY w.id")
    List<Workshop> workshops(String username);

    String SCOPED_DEVICES = """
        SELECT d.id,d.code,d.name,w.id AS workshop_id,w.name AS workshop,d.station
        FROM device d JOIN workshop w ON w.id=d.workshop_id
        JOIN user_workshop uw ON uw.workshop_id=w.id WHERE uw.username=#{username}
        """;

    @Select("<script>" + SCOPED_DEVICES + """
        <if test='workshopId != null'> AND w.id=#{workshopId}</if>
        <if test='code != null and code != ""'> AND strpos(lower(d.code),lower(#{code})) > 0</if>
        ORDER BY d.code</script>
        """)
    List<Device> devices(String username, Long workshopId, String code);

    @Select(SCOPED_DEVICES + " AND d.id=#{id}")
    Device device(String username, long id);
}
