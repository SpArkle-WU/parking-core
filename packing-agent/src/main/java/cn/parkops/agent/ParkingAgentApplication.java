package cn.parkops.agent;

import cn.parkops.agent.config.AgentProperties;
import cn.parkops.agent.config.SessionMysqlProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({AgentProperties.class, SessionMysqlProperties.class})
public class ParkingAgentApplication {
    public static void main(String[] args) {
        SpringApplication.run(ParkingAgentApplication.class, args);
    }
}
