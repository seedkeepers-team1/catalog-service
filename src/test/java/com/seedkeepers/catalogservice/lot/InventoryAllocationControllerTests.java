package com.seedkeepers.catalogservice.lot;

import java.time.OffsetDateTime;
import java.util.UUID;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InventoryAllocationController.class)
@Import(SecurityConfig.class)
class InventoryAllocationControllerTests {

    private static final UUID ORDER = UUID.fromString("3f1c9a52-8d4e-4b7a-9f61-2c5e8d7a1b30");
    private static final String PATH = "/internal/lots/1/allocations";
    private static final String BODY = """
            {"orderId":"3f1c9a52-8d4e-4b7a-9f61-2c5e8d7a1b30","packets":2}
            """;
    private static final InventoryAllocation RECEIPT = new InventoryAllocation(ORDER, 1L, "maya-sub", 2,
            OffsetDateTime.parse("2026-12-09T12:00:00Z"));

    @Autowired
    MockMvc mvc;

    @MockitoBean
    InventoryAllocationService service;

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
    void allocatesWithTokenIdentity() throws Exception {
        when(service.allocate(1L, ORDER, "maya-sub", 2)).thenReturn(RECEIPT);
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(ORDER.toString()))
                .andExpect(jsonPath("$.memberId").value("maya-sub"));
        verify(service).allocate(1L, ORDER, "maya-sub", 2);
    }

    @Test
    void librarianIsRefused() throws Exception {
        mvc.perform(post(PATH).with(librarian()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void noTokenReturns401() throws Exception {
        mvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void zeroPacketsReturns400() throws Exception {
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":\"3f1c9a52-8d4e-4b7a-9f61-2c5e8d7a1b30\",\"packets\":0}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void missingOrderIdReturns400() throws Exception {
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"packets\":1}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void unknownLotReturns404WithCode() throws Exception {
        when(service.allocate(anyLong(), any(), anyString(), anyInt())).thenThrow(new LotNotFoundException(1));
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("LOT_NOT_FOUND"));
    }

    @Test
    void notEnoughPacketsReturns409WithCode() throws Exception {
        when(service.allocate(anyLong(), any(), anyString(), anyInt())).thenThrow(new InsufficientStockException(1));
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void reusedOrderIdReturns409WithCode() throws Exception {
        when(service.allocate(anyLong(), any(), anyString(), anyInt())).thenThrow(new AllocationMismatchException(ORDER));
        mvc.perform(post(PATH).with(member()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALLOCATION_CONFLICT"));
    }
}