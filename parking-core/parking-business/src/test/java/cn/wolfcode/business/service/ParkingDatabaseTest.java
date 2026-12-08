package cn.wolfcode.business.service;

import cn.wolfcode.business.domain.*;
import cn.wolfcode.business.mapper.*;
import cn.wolfcode.business.security.GarageAccess;
import cn.wolfcode.common.core.domain.model.LoginUser;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import org.yaml.snakeyaml.Yaml;
import java.nio.file.*;
import java.net.URI;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="PARKOPS_MYSQL_TEST", matches="true")
class ParkingDatabaseTest {
    private static String database;
    private static Connection admin;
    private static DriverManagerDataSource dataSource;
    private static AlarmEventService service;
    private static BusSensorMapper sensors;
    private static TransactionTemplate transactions;

    @SuppressWarnings("unchecked")
    @BeforeAll static void prepare() throws Exception {
        Map<String,Object> config;
        try (java.io.InputStream in=Files.newInputStream(Paths.get("../parking-admin/src/main/resources/application-druid.yml"))) {
            config=new Yaml().load(in);
        }
        Map<String,Object> master=(Map<String,Object>)((Map<String,Object>)((Map<String,Object>)
                ((Map<String,Object>)config.get("spring")).get("datasource")).get("druid")).get("master");
        URI uri=URI.create(master.get("url").toString().substring(5));
        String root="jdbc:mysql://"+uri.getHost()+":"+uri.getPort()+"/";
        String options="?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&connectTimeout=5000&socketTimeout=15000";
        String username=master.get("username").toString(), password=master.get("password").toString();
        admin=DriverManager.getConnection(root+options,username,password);
        database="parkops_test_"+UUID.randomUUID().toString().replace("-","");
        try (Statement sql=admin.createStatement()) { sql.execute("CREATE DATABASE "+database+" CHARACTER SET utf8mb4"); }
        dataSource=new DriverManagerDataSource(root+database+options,username,password);
        try (Connection c=dataSource.getConnection(); Statement sql=c.createStatement()) {
            sql.execute("CREATE TABLE bus_device(id BIGINT PRIMARY KEY, garage_id BIGINT) ENGINE=InnoDB");
            sql.execute("CREATE TABLE bus_sensor(id BIGINT PRIMARY KEY, garage_id BIGINT, device_code VARCHAR(50), is_delete CHAR(1) DEFAULT '0') ENGINE=InnoDB");
            ScriptUtils.executeSqlScript(c,new FileSystemResource("../../database/migrations/V001__parking_operations.sql"));
            sql.execute("INSERT INTO bus_sensor(id,garage_id,device_id,device_code) VALUES(1,2,3,'test-sensor')");
        }
        MybatisConfiguration configuration=new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(AlarmEventMapper.class);
        configuration.addMapper(BusSensorMapper.class);
        configuration.addMapper(GarageAccessMapper.class);
        MybatisSqlSessionFactoryBean factory=new MybatisSqlSessionFactoryBean();
        factory.setConfiguration(configuration);factory.setDataSource(dataSource);
        SqlSessionTemplate session=new SqlSessionTemplate(factory.getObject());
        sensors=session.getMapper(BusSensorMapper.class);
        service=new AlarmEventService(sensors, event -> { });
        ReflectionTestUtils.setField(service,"baseMapper",session.getMapper(AlarmEventMapper.class));
        ReflectionTestUtils.setField(service,"garageAccess",new GarageAccess(session.getMapper(GarageAccessMapper.class)));
        transactions=new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @AfterAll static void cleanup() throws Exception {
        SecurityContextHolder.clearContext();
        if (admin != null) {
            try {
                if (database != null && database.matches("parkops_test_[a-f0-9]{32}")) {
                    try (Statement sql=admin.createStatement()) { sql.execute("DROP DATABASE "+database); }
                }
            } finally { admin.close(); }
        }
    }
    @BeforeEach void reset() throws Exception {
        try(Connection c=dataSource.getConnection();Statement sql=c.createStatement()) {
            sql.execute("DELETE FROM ops_alarm_event");sql.execute("DELETE FROM sys_user_garage");
        }
    }
    private void sample(String level) {
        transactions.execute(s -> { service.record(sensors.lockById(1L),"50",level,new java.util.Date()); return null; });
    }
    @Test void concurrentSamplesMergeInTheRealDatabase() throws Exception {
        ExecutorService executor=Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start=new CountDownLatch(1);
            List<Future<?>> runs=new ArrayList<>();
            for(int i=0;i<2;i++) runs.add(executor.submit(() -> {try{start.await();sample("1");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new RuntimeException(e);}}));
            start.countDown();for(Future<?> run:runs)run.get(15,TimeUnit.SECONDS);
            try(Connection c=dataSource.getConnection();Statement sql=c.createStatement();ResultSet rows=sql.executeQuery("SELECT COUNT(*),MAX(sample_count) FROM ops_alarm_event")) {
                rows.next();assertEquals(1,rows.getInt(1));assertEquals(2,rows.getInt(2));
            }
        } finally {executor.shutdownNow();}
    }
    @Test void recoveryReleasesUniqueSlotAndAllowsNextEvent() throws Exception {
        sample("1");sample("0");sample("3");
        try(Connection c=dataSource.getConnection();Statement sql=c.createStatement();ResultSet rows=sql.executeQuery("SELECT COUNT(*),SUM(status='ACTIVE'),SUM(status='RECOVERED') FROM ops_alarm_event")) {
            rows.next();assertEquals(2,rows.getInt(1));assertEquals(1,rows.getInt(2));assertEquals(1,rows.getInt(3));
        }
    }
    @Test void actualQueryHonorsGrantAndRevocation() throws Exception {
        sample("1");LoginUser user=new LoginUser();user.setUserId(20L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null));
        try {
            assertTrue(service.find(null,null).isEmpty());
            try(Connection c=dataSource.getConnection();Statement sql=c.createStatement()) {sql.execute("INSERT INTO sys_user_garage VALUES(20,2)");}
            assertEquals(1,service.find(null,null).size());assertTrue(service.find(3L,null).isEmpty());
            try(Connection c=dataSource.getConnection();Statement sql=c.createStatement()) {sql.execute("DELETE FROM sys_user_garage WHERE user_id=20");}
            assertTrue(service.find(null,null).isEmpty());
        } finally {SecurityContextHolder.clearContext();}
    }
    @Test void manualClosureIsDistinctFromRecovery() throws Exception {
        sample("1");LoginUser user=new LoginUser();user.setUserId(1L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user,null));
        try {
            Long id=service.find(2L,"ACTIVE").get(0).getId();
            transactions.execute(s -> {service.close(id,"人工确认处理完成");return null;});
            AlarmEvent closed=service.getById(id);
            assertEquals("CLOSED",closed.getStatus());assertNull(closed.getRecoveredTime());
            assertNotNull(closed.getClosedTime());assertEquals(1L,closed.getClosedBy());
            sample("1");assertEquals(2,service.find(2L,null).size());
        } finally {SecurityContextHolder.clearContext();}
    }
}
