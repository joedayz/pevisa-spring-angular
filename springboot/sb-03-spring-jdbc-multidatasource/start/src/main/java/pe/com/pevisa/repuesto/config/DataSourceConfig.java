package pe.com.pevisa.repuesto.config;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = "pe.com.pevisa.repuesto.repository.jpa",
        entityManagerFactoryRef = "principalEntityManagerFactory",
        transactionManagerRef = "principalTransactionManager")
public class DataSourceConfig {

    // ════════════════════════════════════════════════════════
    // DATASOURCE PRINCIPAL -  JPA
    // ════════════════════════════════════════════════════════

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.hikari")
    public DataSource principalDataSource(@Qualifier("principalDataSourceProperties") DataSourceProperties props) {
        return props.initializeDataSourceBuilder().build();
    }

    @Bean("principalDataSourceProperties")
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties principalDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean("principalEntityManagerFactory")
    @Primary
    public LocalContainerEntityManagerFactoryBean principalEntityManagerFactory(
            @Qualifier("principalDataSource") DataSource dataSource) {

        HibernateJpaVendorAdapter adapter = new HibernateJpaVendorAdapter();
        adapter.setGenerateDdl(true);

        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "create-drop");
        props.put("hibernate.show_sql", true);
        props.put("hibernate.format_sql", true);
        props.put("hibernate.jdbc.batch_size", 50);

        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("pe.com.pevisa.repuesto.model");
        factory.setJpaVendorAdapter(adapter);
        factory.setJpaPropertyMap(props);

        return factory;
    }

    @Bean("principalTransactionManager")
    @Primary
    public PlatformTransactionManager principalTransactionManager(@Qualifier("principalEntityManagerFactory")
                                                                  EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }

    // ════════════════════════════════════════════════════════
    // DATASOURCE LEGADO - JDBC
    // ════════════════════════════════════════════════════════

    @Bean("legadoDataSource")
    @ConfigurationProperties("spring.datasource-legado.hikari")
    public DataSource legadoDataSource(@Qualifier("legadoDataSourceProperties")
                                                     DataSourceProperties props) {
        return props.initializeDataSourceBuilder().build();
    }

    @Bean("legadoDataSourceProperties")
    @ConfigurationProperties("spring.datasource-legado")
    public DataSourceProperties legadoDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean("legadoJdbcClient")
    public JdbcClient legadoJdbcClient(@Qualifier("legadoDataSource") DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}



