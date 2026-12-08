package cn.parkops.agent.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.sql.*;

@Repository
@ConditionalOnProperty(name = "parkops.session.mysql.enabled", havingValue = "true")
public class SessionMysqlRepository {
    private final cn.parkops.agent.config.SessionMysqlProperties properties;
    public SessionMysqlRepository(cn.parkops.agent.config.SessionMysqlProperties properties) { this.properties = properties; }
    @Transactional
    public void append(String userId, String sessionId, String role, String content, String status, String createdAt) {
        try (Connection c = connection()) {
            c.setAutoCommit(false);
            try (PreparedStatement s = c.prepareStatement("INSERT INTO parkops_agent_session(user_id,session_id,updated_at) VALUES (?,?,NOW()) ON DUPLICATE KEY UPDATE updated_at=NOW()")) { s.setString(1,userId); s.setString(2,sessionId); s.executeUpdate(); }
            try (PreparedStatement m = c.prepareStatement("INSERT INTO parkops_agent_message(user_id,session_id,role,content,status,created_at) VALUES (?,?,?,?,?,?)")) { m.setString(1,userId); m.setString(2,sessionId); m.setString(3,role); m.setString(4,content); m.setString(5,status); m.setString(6,createdAt); m.executeUpdate(); }
            c.commit();
        } catch (SQLException e) { throw new IllegalStateException("会话 MySQL 写入失败", e); }
    }
    public List<SessionConversationService.SessionMessage> history(String userId, String sessionId) {
        try (Connection c = connection(); PreparedStatement s = c.prepareStatement("SELECT role,content,status,created_at FROM parkops_agent_message WHERE user_id=? AND session_id=? ORDER BY id")) {
            s.setString(1,userId); s.setString(2,sessionId); try (ResultSet r=s.executeQuery()) { java.util.ArrayList<SessionConversationService.SessionMessage> out=new java.util.ArrayList<>(); while(r.next()) out.add(new SessionConversationService.SessionMessage(r.getString(1),r.getString(2),r.getString(3),r.getString(4))); return out; }
        } catch (SQLException e) { throw new IllegalStateException("会话 MySQL 读取失败", e); }
    }
    public List<SessionConversationService.SessionTranscript> sessions(String userId) {
        try (Connection c=connection(); PreparedStatement s=c.prepareStatement("SELECT session_id,title,summary,custom_title FROM parkops_agent_session WHERE user_id=? ORDER BY updated_at DESC")) { s.setString(1,userId); try(ResultSet r=s.executeQuery()){java.util.ArrayList<SessionConversationService.SessionTranscript> out=new java.util.ArrayList<>(); while(r.next()){String id=r.getString(1); out.add(new SessionConversationService.SessionTranscript(id,history(userId,id),r.getString(2),r.getString(3),r.getBoolean(4)));} return out;} } catch(SQLException e){throw new IllegalStateException("会话 MySQL列表失败",e);}
    }

    @Transactional
    public void delete(String userId, String sessionId) {
        try(Connection c=connection()){c.setAutoCommit(false); for(String sql:List.of("DELETE FROM parkops_agent_message WHERE user_id=? AND session_id=?","DELETE FROM parkops_agent_session WHERE user_id=? AND session_id=?")){try(PreparedStatement s=c.prepareStatement(sql)){s.setString(1,userId);s.setString(2,sessionId);s.executeUpdate();}} c.commit();}catch(SQLException e){throw new IllegalStateException("会话 MySQL删除失败",e);}
    }
    public void rename(String userId, String sessionId, String title) {
        update("UPDATE parkops_agent_session SET title=?,custom_title=1,updated_at=NOW() WHERE user_id=? AND session_id=?", title, userId, sessionId);
    }
    public void updateGeneratedTitle(String userId, String sessionId, String title, String summary) {
        update("UPDATE parkops_agent_session SET title=CASE WHEN custom_title=0 THEN ? ELSE title END,summary=?,updated_at=NOW() WHERE user_id=? AND session_id=?", title, summary, userId, sessionId);
    }
    private void update(String sql,String... args){try(Connection c=connection();PreparedStatement s=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)s.setString(i+1,args[i]);s.executeUpdate();}catch(SQLException e){throw new IllegalStateException("会话 MySQL更新失败",e);}}
    private Connection connection() throws SQLException { return DriverManager.getConnection(properties.url(), properties.username(), properties.password()); }
}
