package com.seedkeepers.catalogservice.lot;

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

    private static final String NEW_LOT = """
            {"variety":"Brandywine tomato","packets":4}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LotService service;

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
    void librarianRegistersLot() throws Exception {
        when(service.register(any())).thenReturn(new Lot(4L, "Brandywine tomato", 4, 0));
        mvc.perform(post("/lots").with(librarian())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_LOT))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.packets").value(4));
        verify(service).register(new NewLotRequest("Brandywine tomato", 4));
    }

    @Test
    void memberCannotRegister() throws Exception {
        mvc.perform(post("/lots").with(member())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_LOT))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post("/lots").contentType(MediaType.APPLICATION_JSON).content(NEW_LOT))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void blankVarietyReturns400() throws Exception {
        mvc.perform(post("/lots").with(librarian())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variety\":\"  \",\"packets\":4}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        verifyNoInteractions(service);
    }

    @Test
    void zeroPacketsReturns400() throws Exception {
        mvc.perform(post("/lots").with(librarian())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variety\":\"Brandywine tomato\",\"packets\":0}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void fractionalPacketsReturns400() throws Exception {
        mvc.perform(post("/lots").with(librarian())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variety\":\"Brandywine tomato\",\"packets\":1.5}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void oldReservationRouteIsGone() throws Exception {
        mvc.perform(post("/lots/1/reservations").with(member())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packets\":1,\"growingPlan\":\"Home garden\"}"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(service);
    }
}