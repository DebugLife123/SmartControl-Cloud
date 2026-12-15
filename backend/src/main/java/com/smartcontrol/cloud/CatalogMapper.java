package com.smartcontrol.cloud;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface CatalogMapper {
    record Account(String username, String passwordHash, String displayName, boolean enabled) {}
    record Workshop(long id, String name) {}
    record Team(long id, String name, long workshopId, String workshop, long factoryId, String factory) {}
    record Device(long id, String code, String name, long workshopId, String workshop, String station, long teamId, String team) {}

    @Select("SELECT username, password_hash, display_name, enabled FROM app_user WHERE username=#{username}")
    Account account(String username);
    @Select("SELECT r.name FROM user_role ur JOIN app_role r ON r.code=ur.role_code WHERE ur.username=#{username} ORDER BY r.code")
    List<String> roles(String username);
    @Select("SELECT w.id,w.name FROM workshop w JOIN (SELECT DISTINCT t.workshop_id FROM user_authorized_team uat JOIN team t ON t.id=uat.team_id WHERE uat.username=#{username}) x ON x.workshop_id=w.id ORDER BY w.id")
    List<Workshop> workshops(String username);
    @Select("SELECT DISTINCT t.id,t.name,t.workshop_id,w.name AS workshop,w.factory_id,f.name AS factory FROM user_authorized_team uat JOIN team t ON t.id=uat.team_id JOIN workshop w ON w.id=t.workshop_id JOIN factory f ON f.id=w.factory_id WHERE uat.username=#{username} ORDER BY t.id")
    List<Team> teams(String username);

    String SCOPED_DEVICES = """
        SELECT d.id,d.code,d.name,w.id AS workshop_id,w.name AS workshop,d.station,d.team_id,t.name AS team
        FROM device d JOIN workshop w ON w.id=d.workshop_id JOIN team t ON t.id=d.team_id
        JOIN user_authorized_team uat ON uat.team_id=d.team_id WHERE uat.username=#{username}
        """;
    @Select("<script>" + SCOPED_DEVICES + """
        <if test='workshopId != null'> AND w.id=#{workshopId}</if>
        <if test='code != null and code != ""'> AND strpos(lower(d.code),lower(#{code})) > 0</if>
        ORDER BY d.code</script>
        """)
    List<Device> devices(String username, Long workshopId, String code);
    @Select(SCOPED_DEVICES + " AND d.id=#{id}") Device device(String username, long id);
}
