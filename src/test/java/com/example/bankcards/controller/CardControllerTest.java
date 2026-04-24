package com.example.bankcards.controller;

import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.Role;
import com.example.bankcards.entity.User;
import com.example.bankcards.service.CardService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CardService cardService;

    private CardResponse cardResponse;
    private User mockUser;

    @BeforeEach
    void setUp() {
        cardResponse = new CardResponse();
        cardResponse.setId(1L);
        cardResponse.setMaskedCardNumber("**** **** **** 3456");
        cardResponse.setCardHolderName("Test User");
        cardResponse.setExpiryDate(LocalDate.now().plusYears(2));
        cardResponse.setStatus(CardStatus.ACTIVE);
        cardResponse.setBalance(new BigDecimal("1000.00"));
        cardResponse.setUserId(1L);

        mockUser = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@test.com")
                .password("encoded")
                .role(Role.USER)
                .build();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void getAllCards_asAdmin_success() throws Exception {
        when(cardService.getAllCards(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(cardResponse)));

        mockMvc.perform(get("/api/cards/admin")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].maskedCardNumber")
                        .value("**** **** **** 3456"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void getAllCards_asUser_forbidden() throws Exception {
        mockMvc.perform(get("/api/cards/admin")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void blockCard_asAdmin_success() throws Exception {
        cardResponse.setStatus(CardStatus.BLOCKED);
        when(cardService.blockCard(1L)).thenReturn(cardResponse);

        mockMvc.perform(patch("/api/cards/admin/1/block")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void activateCard_asAdmin_success() throws Exception {
        cardResponse.setStatus(CardStatus.ACTIVE);
        when(cardService.activateCard(1L)).thenReturn(cardResponse);

        mockMvc.perform(patch("/api/cards/admin/1/activate")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void getMyCards_asUser_success() throws Exception {
        when(cardService.getUserCards(eq(1L), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(cardResponse)));

        mockMvc.perform(get("/api/cards/my")
                        .with(user(mockUser))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].userId").value(1));
    }

    @Test
    void requestBlock_asUser_success() throws Exception {
        cardResponse.setStatus(CardStatus.BLOCKED);
        when(cardService.requestBlock(eq(1L), eq(1L))).thenReturn(cardResponse);

        mockMvc.perform(patch("/api/cards/my/1/block")
                        .with(user(mockUser))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
    }

    @Test
    void transfer_asUser_success() throws Exception {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("100.00"));

        doNothing().when(cardService).transfer(any(TransferRequest.class), eq(1L));

        mockMvc.perform(post("/api/cards/my/transfer")
                        .with(user(mockUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());
    }

    @Test
    void transfer_invalidRequest_returnsBadRequest() throws Exception {
        TransferRequest request = new TransferRequest();

        mockMvc.perform(post("/api/cards/my/transfer")
                        .with(user(mockUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}
