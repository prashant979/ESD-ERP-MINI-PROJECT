package com.esd.erp.controller;

import com.esd.erp.config.SecurityConfig;
import com.esd.erp.dto.EmployeeResponse;
import com.esd.erp.dto.LoginResponse;
import com.esd.erp.exception.ForbiddenException;
import com.esd.erp.exception.InvalidCredentialsException;
import com.esd.erp.exception.ServiceUnavailableException;
import com.esd.erp.security.JsonAccessDeniedHandler;
import com.esd.erp.security.JsonAuthenticationEntryPoint;
import com.esd.erp.security.JwtService;
import com.esd.erp.security.TokenDenylist;
import com.esd.erp.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;

import static com.esd.erp.TestData.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Login endpoints. IDs AC-xx match the test case sheet. */
@WebMvcTest(controllers = AuthController.class)
@Import({SecurityConfig.class, JwtService.class, TokenDenylist.class,
        JsonAuthenticationEntryPoint.class, JsonAccessDeniedHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=" + JWT_SECRET,
        "jwt.expiration-seconds=3600",
        "app.cors.allowed-origin=http://localhost:5173"
})
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;

    @MockitoBean AuthService authService;

    private static final EmployeeResponse ADMIN =
            new EmployeeResponse(1L, "Priya Sharma", "admin@gmail.com", "Placement Head", "Outreach", "ADMIN", null);

    private org.springframework.test.web.servlet.ResultActions google(String body) throws Exception {
        return mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("AC-01 valid Google token returns our JWT and the role (no auth needed)")
    void loginOk() throws Exception {
        when(authService.loginWithGoogle("good-token"))
                .thenReturn(new LoginResponse("our.jwt.token", "our.jwt.token","Bearer", 3600, ADMIN));

        google("{\"idToken\":\"good-token\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("our.jwt.token"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.employee.role").value("ADMIN"));
    }

    @Test
    @DisplayName("AC-02 missing idToken gives 400")
    void missingToken() throws Exception {
        google("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.idToken").value("Google ID token is required"));
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("AC-03 blank idToken gives 400")
    void blankToken() throws Exception {
        google("{\"idToken\":\"   \"}").andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("AC-04 invalid Google token gives 401")
    void invalidToken() throws Exception {
        when(authService.loginWithGoogle(anyString()))
                .thenThrow(new InvalidCredentialsException("Invalid Google sign-in token"));
        google("{\"idToken\":\"fake\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid Google sign-in token"));
    }

    @Test
    @DisplayName("AC-05 non-employee / non-Outreach gives 403")
    void forbidden() throws Exception {
        when(authService.loginWithGoogle(anyString()))
                .thenThrow(new ForbiddenException("Access restricted to the Outreach department"));
        google("{\"idToken\":\"x\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("Outreach")));
    }

    @Test
    @DisplayName("AC-06 Google unreachable gives 503")
    void googleDown() throws Exception {
        when(authService.loginWithGoogle(anyString()))
                .thenThrow(new ServiceUnavailableException("Could not contact Google", new IOException()));
        google("{\"idToken\":\"x\"}").andExpect(status().isServiceUnavailable());
    }

    @Test
    @DisplayName("AC-07 login works even if an old/garbage Authorization header is sent")
    void loginIgnoresBadHeader() throws Exception {
        when(authService.loginWithGoogle("good-token"))
                .thenReturn(new LoginResponse("our.jwt.token", "our.jwt.token", "Bearer", 3600, ADMIN));
        mvc.perform(post("/api/auth/google").header(HttpHeaders.AUTHORIZATION, "Bearer garbage")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"idToken\":\"good-token\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("AC-08 /me without token gives 401; with token gives the employee")
    void me() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());

        when(authService.currentEmployee("admin@gmail.com")).thenReturn(ADMIN);
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtService.generateToken(outreachAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("admin@gmail.com"));
    }

    @Test
    @DisplayName("AC-09 logout with a token gives 204 and revokes that token")
    void logout() throws Exception {
        String token = jwtService.generateToken(outreachUser());
        mvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        verify(authService).logout(token);
    }

    @Test
    @DisplayName("AC-10 logout without a token gives 401")
    void logoutNoToken() throws Exception {
        mvc.perform(post("/api/auth/logout")).andExpect(status().isUnauthorized());
    }
}
