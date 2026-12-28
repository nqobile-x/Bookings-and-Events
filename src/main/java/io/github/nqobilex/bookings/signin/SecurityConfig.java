package io.github.nqobilex.bookings.signin;

import io.github.nqobilex.bookings.business.BusinessFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.ott.GenerateOneTimeTokenRequest;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.annotation.authorization.EnableMultiFactorAuthentication;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.header.writers.CrossOriginEmbedderPolicyHeaderWriter.CrossOriginEmbedderPolicy;
import org.springframework.security.web.header.writers.CrossOriginOpenerPolicyHeaderWriter.CrossOriginOpenerPolicy;
import org.springframework.security.web.header.writers.CrossOriginResourcePolicyHeaderWriter.CrossOriginResourcePolicy;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;

import java.util.Map;

import static org.springframework.security.authorization.AuthorityAuthorizationManager.hasAuthority;

/** Every page needs a password and an emailed code unless it is listed here as open. */
@Configuration
@EnableMultiFactorAuthentication(authorities = {
        FactorGrantedAuthority.PASSWORD_AUTHORITY, FactorGrantedAuthority.OTT_AUTHORITY})
class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private static final String PAGE_RULES = "default-src 'none'; style-src 'self'; img-src 'self'; "
            + "form-action 'self'; base-uri 'none'; frame-ancestors 'none'";

    /** The algorithm's name is stored with each hash, so it can be replaced without locking anyone out. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("argon2id",
                Map.of("argon2id", new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2)));
    }

    @Bean
    LimitedPasswordCheck passwordCheck(Users users, SignInLimits limits, PasswordEncoder encoder) {
        var check = new LimitedPasswordCheck(users, limits);
        check.setPasswordEncoder(encoder);
        return check;
    }

    @Bean
    SecurityFilterChain pages(HttpSecurity http, LimitedPasswordCheck passwordCheck, SignInCodes codes,
                              BusinessFilter businessFilter) throws Exception {
        return http
                .authenticationProvider(passwordCheck)
                .authorizeHttpRequests(rules -> rules
                        .requestMatchers("/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/app.css", "/actuator/health").permitAll()
                        .requestMatchers("/sign-in").permitAll()
                        .requestMatchers("/sign-in/code/**").access(hasAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY))
                        .requestMatchers("/app/setup/**").access(fullySignedInAnd(BusinessFilter.owner()))
                        .requestMatchers("/app/**").access(fullySignedInAnd(BusinessFilter.member()))
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/sign-in").usernameParameter("email")
                        .successHandler(sendCode(codes)))
                .oneTimeTokenLogin(code -> code.loginPage("/sign-in/code").loginProcessingUrl("/sign-in/code")
                        .tokenGeneratingUrl("/sign-in/code/new").showDefaultSubmitPage(false)
                        .tokenService(codes)
                        .generateRequestResolver(request -> {
                            var who = SecurityContextHolder.getContext().getAuthentication();
                            return SignInCodes.gavePassword(who) ? new GenerateOneTimeTokenRequest(who.getName()) : null;
                        })
                        .tokenGenerationSuccessHandler((request, response, token) ->
                                response.sendRedirect("/sign-in/code?sent"))
                        .successHandler((request, response, who) -> {
                            log.info("signed in: {}", who.getPrincipal());
                            response.sendRedirect("/app/today");
                        })
                        .failureHandler((request, response, problem) -> response.sendRedirect("/sign-in/code?wrong")))
                .logout(out -> out.logoutUrl("/sign-out").logoutSuccessUrl("/sign-in?out"))
                .addFilterBefore(businessFilter, AuthorizationFilter.class)
                .headers(headers -> headers
                        .contentSecurityPolicy(policy -> policy.policyDirectives(PAGE_RULES))
                        .referrerPolicy(policy -> policy.policy(ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(policy -> policy.policy("camera=(), geolocation=(), microphone=()"))
                        // Other websites can't load our pages or files, or keep hold of a window that shows them.
                        .crossOriginResourcePolicy(policy -> policy.policy(CrossOriginResourcePolicy.SAME_ORIGIN))
                        .crossOriginOpenerPolicy(policy -> policy.policy(CrossOriginOpenerPolicy.SAME_ORIGIN))
                        .crossOriginEmbedderPolicy(policy -> policy.policy(CrossOriginEmbedderPolicy.REQUIRE_CORP)))
                .build();
    }

    private static AuthorizationManager<RequestAuthorizationContext> fullySignedInAnd(
            AuthorizationManager<RequestAuthorizationContext> rule) {
        return AuthorizationManagers.allOf(hasAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY),
                hasAuthority(FactorGrantedAuthority.OTT_AUTHORITY), rule);
    }

    private static AuthenticationSuccessHandler sendCode(SignInCodes codes) {
        return (request, response, who) -> {
            try {
                codes.generate(new GenerateOneTimeTokenRequest(who.getName()));
                response.sendRedirect("/sign-in/code");
            } catch (MailException e) {
                log.error("sign-in code not sent: {}", e.getClass().getSimpleName());
                response.sendRedirect("/sign-in/code?unsent");
            }
        };
    }
}
