package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.dto.InspectionCheckItem;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.*;
import cn.wolfcode.business.service.impl.BusInspectionOrderServiceImpl;
import cn.wolfcode.common.core.domain.entity.SysUser;
import cn.wolfcode.common.core.domain.model.LoginUser;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.yaml.snakeyaml.Yaml;
import java.net.URI;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Isolated MySQL schema only: proves actual transaction rollback and migration repeatability. */
@EnabledIfEnvironmentVariable(named = "PARKOPS_MYSQL_TEST", matches = "true")
class InspectionClosedLoopDatabaseTest {
    static Connection admin;
    static String database;
    static DriverManagerDataSource dataSource;
    static AlarmEventMapper alarms;
    static AlarmResolutionRecordMapper records;
    static BusInspectionOrderMapper orders;
    static InspectionExecutionMapper executions;
    static InspectionExecutionService executionService;
    static BusInspectionOrderServiceImpl orderService;
    static GarageAccess access;
    AlarmResolutionRecordService target;
    AlarmResolutionRecordService service;

    @SuppressWarnings("unchecked")
    @BeforeAll static void prepare() throws Exception {
        Map<String, Object> config;
        try (java.io.InputStream in = Files.newInputStream(Paths.get("../parking-admin/src/main/resources/application-druid.yml"))) {
            config = new Yaml().load(in);
        }
        Map<String, Object> master = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>)
                ((Map<String, Object>) config.get("spring")).get("datasource")).get("druid")).get("master");
        URI uri = URI.create(master.get("url").toString().substring(5));
        String source = uri.getPath().substring(1);
        if (!source.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("Invalid source schema");
        String root = "jdbc:mysql://" + uri.getHost() + ":" + uri.getPort() + "/";
        String options = "?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&connectTimeout=5000&socketTimeout=15000";
        String user = master.get("username").toString(), password = master.get("password").toString();
        admin = DriverManager.getConnection(root + options, user, password);
        database = "parkops_test_inspection_" + UUID.randomUUID().toString().replace("-", "");
        try (Statement sql = admin.createStatement()) { sql.execute("CREATE DATABASE " + database + " CHARACTER SET utf8mb4"); }
        dataSource = new DriverManagerDataSource(root + database + options, user, password);
        try (Connection c = dataSource.getConnection(); Statement sql = c.createStatement()) {
            for (String table : Arrays.asList("bus_inspection_order", "ops_alarm_event", "sys_menu", "sys_role_menu"))
                sql.execute("CREATE TABLE " + table + " LIKE `" + source + "`." + table);
            ScriptUtils.executeSqlScript(c, new FileSystemResource("../../database/migrations/告警处置记录与巡检草稿幂等.sql"));
            for (int repeat = 0; repeat < 2; repeat++)
                ScriptUtils.executeSqlScript(c, new FileSystemResource("../../database/migrations/巡检执行检查项与人工复核.sql"));
        }
        MybatisConfiguration configuration = new MybatisConfiguration(); configuration.setMapUnderscoreToCamelCase(true);
        for (Class<?> mapper : Arrays.asList(AlarmEventMapper.class, AlarmResolutionRecordMapper.class, BusInspectionOrderMapper.class,
                InspectionExecutionMapper.class, GarageAccessMapper.class)) configuration.addMapper(mapper);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setConfiguration(configuration); factory.setDataSource(dataSource);
        SqlSessionTemplate session = new SqlSessionTemplate(factory.getObject());
        alarms = session.getMapper(AlarmEventMapper.class); records = session.getMapper(AlarmResolutionRecordMapper.class);
        orders = session.getMapper(BusInspectionOrderMapper.class); executions = session.getMapper(InspectionExecutionMapper.class);
        access = new GarageAccess(session.getMapper(GarageAccessMapper.class));
        executionService = new InspectionExecutionService(executions, orders, access);
        orderService = new BusInspectionOrderServiceImpl();
        ReflectionTestUtils.setField(orderService, "baseMapper", orders);
        ReflectionTestUtils.setField(orderService, "busInspectionOrderMapper", orders);
        ReflectionTestUtils.setField(orderService, "garageAccess", access);
        ReflectionTestUtils.setField(orderService, "assetIntegrity", mock(AssetIntegrity.class));
        ReflectionTestUtils.setField(orderService, "executionService", executionService);
    }

    @AfterAll static void cleanup() throws Exception {
        SecurityContextHolder.clearContext();
        if (admin != null) try {
            if (database != null && database.matches("parkops_test_inspection_[a-f0-9]{32}"))
                try (Statement sql = admin.createStatement()) { sql.execute("DROP DATABASE " + database); }
        } finally { admin.close(); }
    }

    @BeforeEach void setup() throws Exception {
        try (Connection c = dataSource.getConnection(); Statement sql = c.createStatement()) {
            for (String table : Arrays.asList("ops_inspection_execution", "ops_alarm_resolution", "bus_inspection_order", "ops_alarm_event"))
                sql.execute("DELETE FROM " + table);
        }
        SysUser user = new SysUser(); user.setUserId(1L); user.setUserName("admin");
        LoginUser login = new LoginUser(user, null); login.setUserId(1L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(login, null));
        AlarmEvent alarm = new AlarmEvent(); alarm.setId(5L); alarm.setGarageId(2L); alarm.setDeviceId(17L); alarm.setSensorId(4L);
        alarm.setRuleCode("POWER"); alarm.setAlarmLevel("1"); alarm.setStatus("ACTIVE");
        alarm.setLastValue("1"); alarm.setSampleCount(1L);
        alarm.setFirstTime(new java.util.Date()); alarm.setLastTime(new java.util.Date()); alarms.insert(alarm);
        AlarmResolutionRecord record = new AlarmResolutionRecord(); record.setId(11L); record.setAlarmId(5L); record.setGarageId(2L);
        record.setDeviceId(17L); record.setOperatorUserId(1L); record.setStatus("DRAFT"); record.setAlarmSnapshot("{}");
        record.setDiagnosisContent("{}"); record.setKnowledgeReferences("[{\"citation\":\"manual/v2\"}]"); record.setCreateTime(new java.util.Date());
        records.insert(record);
        target = new AlarmResolutionRecordService(alarms, orders);
        ReflectionTestUtils.setField(target, "baseMapper", records); ReflectionTestUtils.setField(target, "garageAccess", access);
        ReflectionTestUtils.setField(target, "orderService", orderService); ReflectionTestUtils.setField(target, "executionService", executionService);
        ProxyFactory proxy = new ProxyFactory(target); proxy.setProxyTargetClass(true);
        proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(dataSource), new AnnotationTransactionAttributeSource()));
        service = (AlarmResolutionRecordService) proxy.getProxy();
    }
    @AfterEach void clearUser() { SecurityContextHolder.clearContext(); }

    @Test void migrationIsRepeatableAndConfirmationCommitsAllRelations() throws Exception {
        BusInspectionOrder created = service.confirmInspection(11L, draft());
        BusInspectionOrder again = service.confirmInspection(11L, draft());
        assertEquals(created.getId(), again.getId());
        assertEquals(created.getId(), records.selectById(11L).getInspectionOrderId());
        assertEquals(11L, executions.selectById(created.getId()).getResolutionId());
        assertEquals(5L, executions.selectById(created.getId()).getAlarmId());
        try (Connection c = dataSource.getConnection(); Statement sql = c.createStatement();
             ResultSet rows = sql.executeQuery("SELECT COUNT(*) FROM sys_menu WHERE menu_id IN (3370,3371)")) {
            rows.next(); assertEquals(2, rows.getInt(1));
        }
    }

    @Test void failedResolutionLinkRollsBackOrderAndChecklistInRealDatabase() throws Exception {
        AlarmResolutionRecordMapper failed = mock(AlarmResolutionRecordMapper.class, delegatesTo(records));
        doReturn(0).when(failed).updateById(any(AlarmResolutionRecord.class));
        ReflectionTestUtils.setField(target, "baseMapper", failed);
        assertThrows(IllegalStateException.class, () -> service.confirmInspection(11L, draft()));
        assertEquals("DRAFT", records.selectById(11L).getStatus());
        try (Connection c = dataSource.getConnection(); Statement sql = c.createStatement()) {
            for (String table : Arrays.asList("bus_inspection_order", "ops_inspection_execution")) {
                try (ResultSet rows = sql.executeQuery("SELECT COUNT(*) FROM " + table)) { rows.next(); assertEquals(0, rows.getInt(1)); }
            }
        }
    }

    private static org.mockito.stubbing.Answer<Object> delegatesTo(Object delegate) {
        return org.mockito.AdditionalAnswers.delegatesTo(delegate);
    }
    private static BusInspectionOrder draft() {
        BusInspectionOrder value = new BusInspectionOrder(); value.setOrderNo("AI1234567890"); value.setGarageId(2L); value.setDeviceId(17L);
        value.setInspectionType("1"); value.setPriority("1"); value.setDescription("现场核对电源");
        InspectionCheckItem item = new InspectionCheckItem(); item.setId("V1"); item.setAction("检查接线"); item.setExpectedResult("接线牢固");
        item.setCitationIds(Collections.singletonList("manual/v2")); value.setInspectionItems(Collections.singletonList(item)); return value;
    }
}
