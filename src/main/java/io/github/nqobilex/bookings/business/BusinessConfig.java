package io.github.nqobilex.bookings.business;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
class BusinessConfig {

    @Bean
    BusinessFilter businessFilter(Memberships memberships) {
        return new BusinessFilter(memberships);
    }

    /** The security chain runs this filter. Without this line the server would run it a second time. */
    @Bean
    FilterRegistrationBean<BusinessFilter> businessFilterOnlyInSecurityChain(BusinessFilter filter) {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    @Order(0)
    ApplicationRunner refusePowerfulDatabaseLogin(JdbcClient jdbc) {
        return args -> checkDatabaseLogin(jdbc);
    }

    /** Row level security doesn't apply to superusers, so the app refuses to run as one. */
    static void checkDatabaseLogin(JdbcClient jdbc) {
        boolean skipsRules = jdbc.sql("SELECT rolsuper OR rolbypassrls FROM pg_roles WHERE rolname = current_user")
                .query(Boolean.class).single();
        if (skipsRules) {
            throw new IllegalStateException("The app's database login can skip row level security. "
                    + "Use booking_app, not a superuser.");
        }
    }
}
