package com.smarthrms.recruitment;

import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

@Configuration
public class RecruitmentSchema {
    @Bean("recruitmentSchemaReady")
    public Boolean recruitmentSchemaReady(DataSource dataSource) {
        // New tables only; existing recruitment tables and data are not modified.
        new ResourceDatabasePopulator(new ClassPathResource("hirenexus-recruitment.sql")).execute(dataSource);
        return Boolean.TRUE;
    }
}
