package com.expensedatabase;

import com.expensedatabase.cli.ExpenseCli;
import com.expensedatabase.config.AppProperties;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import picocli.CommandLine;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class ExpenseReportingApplication {
    public static void main(String[] args) {
        boolean serve = args.length == 0 || "serve".equals(args[0]);
        SpringApplication application = new SpringApplication(ExpenseReportingApplication.class);
        application.setBannerMode(Banner.Mode.OFF);
        application.setWebApplicationType(serve ? WebApplicationType.SERVLET : WebApplicationType.NONE);
        ConfigurableApplicationContext context = application.run(args);

        if (!serve) {
            int exitCode = context.getBean(ExpenseCli.class).execute(args);
            int springExitCode = SpringApplication.exit(context, () -> exitCode);
            System.exit(springExitCode);
        }
    }
}
