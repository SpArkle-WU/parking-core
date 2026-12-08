package cn.wolfcode;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * 启动程序
 * 
 * @author vehiclecove
 */
@SpringBootApplication(exclude = { DataSourceAutoConfiguration.class })
public class ParkingCoreApplication
{
    public static void main(String[] args)
    {
        // System.setProperty("spring.devtools.restart.enabled", "false");
        SpringApplication.run(ParkingCoreApplication.class, args);
        System.out.println("ParkOps parking core started.");
    }

    /**
     * 配置Mybatis-Plus分页插件
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 分页插件，指定数据库类型
        PaginationInnerInterceptor paginationInnerInterceptor = new PaginationInnerInterceptor(DbType.MYSQL);

        // 常用配置项
        paginationInnerInterceptor.setOverflow(false);    // false：超出最大页返回空；true：回到第一页
        paginationInnerInterceptor.setMaxLimit(1000L);    // 单页最大条数，防止一次性查大量数据
        paginationInnerInterceptor.setOptimizeJoin(true); // join优化

        interceptor.addInnerInterceptor(paginationInnerInterceptor);
        return interceptor;
    }
}
