package com.orderengine.order;

import com.orderengine.order.config.ResourceServerSecurityConfig;
import com.orderengine.order.controller.AuthCheckController;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthCheckController.class)
@Import(ResourceServerSecurityConfig.class)
class SecurityBaselineTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/orders/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void adminCannotCallCustomerOnlyEndpointReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/orders/me")
                        .with(jwt().jwt(j -> j.subject("admin_01"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void customerCannotAccessAnotherCustomersResourceReturns403() throws Exception {
        mockMvc.perform(get("/api/v1/orders/customers/cust_99999/access-check")
                        .with(jwt().jwt(j -> j.subject("cust_98412"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCanAccessOwnResourceReturns200() throws Exception {
        mockMvc.perform(get("/api/v1/orders/customers/cust_98412/access-check")
                        .with(jwt().jwt(j -> j.subject("cust_98412"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access").value("GRANTED"));
    }
}