package cn.parkops.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.ai.mcp.server.common.autoconfigure.ToolCallbackConverterAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(exclude = ToolCallbackConverterAutoConfiguration.class)
@ConfigurationPropertiesScan
public class ParkingMcpApplication {
    public static void main(String[] args) {
        SpringApplication.run(ParkingMcpApplication.class, args);
    }
}
