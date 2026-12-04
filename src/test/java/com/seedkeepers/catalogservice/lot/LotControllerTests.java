package com.seedkeepers.catalogservice.lot;

import java.time.Instant;
import java.util.List;
import com.seedkeepers.catalogservice.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LotController.class)
@Import(SecurityConfig.class)
class LotControllerTests {

    private static final String PATH = "/lots/1/reservations";
    private static final String BODY = """
            {"packets":2,"growingPlan":"Home garden"}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ReservationService service;

    @MockitoBean
    JwtDecoder decoder;

    private static RequestPostProcessor member() {
        return jwt().jwt(token -> token.subject("maya-sub"))
                .authorities(new SimpleGrantedAuthority("ROLE_member"));
    }

    private static RequestPostProcessor librarian() {
        return jwt().jwt(token -> token.subject("lena-sub"))
                .authorities(new SimpleGrantedAuthority("ROLE_librarian"));
    }

    @Test
    void memberBrowsesLots() throws Exception {
        when(service.availableLots()).thenReturn(List.of(new Lot(1L, "Cherokee Purple tomato", 5, 0)));
        mvc.perform(get("/lots").with(member()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].packets").value(5));
    }

    @Test
    void librarianBrowsesLots() throws Exception {
        when(service.availableLots()).thenReturn(List.of());
        mvc.perform(get("/lots").with(librarian()))
                .andExpect(status().isOk());
    }

    @Test
    void memberReservesWithTokenIdentity() throws Exception {
        var saved = new Reservation(10L, 1L, "maya-sub", 2, "Home garden",
                Instant.parse("2026-12-02T12:00:00Z"));
        when(service.reserve(eq(1L), eq("maya-sub"), any())).thenReturn(saved);
        mvc.perform(post(PATH).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"packets":2,"growingPlan":"Home garden","memberId":"milo"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.memberId").value("maya-sub"));
        verify(service).reserve(1L, "maya-sub", new ReservationRequest(2, "Home garden"));
    }

    @Test
    void zeroPacketsReturns400() throws Exception {
        mvc.perform(post(PATH).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packets\":0,\"growingPlan\":\"Home garden\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(service);
    }

    @Test
    void fractionalPacketsReturns400() throws Exception {
        mvc.perform(post(PATH).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packets\":1.5,\"growingPlan\":\"Home garden\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void missingGrowingPlanReturns400() throws Exception {
        mvc.perform(post(PATH).with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packets\":1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void librarianCannotReserve() throws Exception {
        mvc.perform(post(PATH).with(librarian()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void unknownLotReturns404() throws Exception {
        when(service.reserve(eq(999L), eq("maya-sub"), any())).thenThrow(new LotNotFoundException(999));
        mvc.perform(post("/lots/999/reservations").with(member())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void notEnoughPacketsReturns409() throws Exception {
        when(service.reserve(eq(1L), eq("maya-sub"), any())).thenThrow(new InsufficientStockException(1));
        mvc.perform(post(PATH).with(member())
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409));
    }
}