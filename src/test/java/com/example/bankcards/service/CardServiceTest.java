package com.example.bankcards.service;

import com.example.bankcards.dto.card.CardRequest;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.Role;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.BadRequestException;
import com.example.bankcards.exception.ResourceNotFoundException;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.util.CardEncryptionUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CardEncryptionUtil encryptionUtil;

    @InjectMocks
    private CardService cardService;

    private User user;
    private Card activeCard;
    private Card secondCard;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .username("testuser")
                .email("test@test.com")
                .role(Role.USER)
                .build();

        activeCard = Card.builder()
                .id(1L)
                .cardNumberEncrypted("encrypted1")
                .cardHolderName("Test User")
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("1000.00"))
                .user(user)
                .build();

        secondCard = Card.builder()
                .id(2L)
                .cardNumberEncrypted("encrypted2")
                .cardHolderName("Test User")
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("500.00"))
                .user(user)
                .build();
    }

    @Test
    void createCard_success() {
        CardRequest request = new CardRequest();
        request.setCardNumber("1234567890123456");
        request.setCardHolderName("Test User");
        request.setExpiryDate(LocalDate.now().plusYears(2));

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(encryptionUtil.encrypt("1234567890123456")).thenReturn("encrypted1");
        when(cardRepository.existsByCardNumberEncrypted("encrypted1")).thenReturn(false);
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);
        when(encryptionUtil.decrypt("encrypted1")).thenReturn("1234567890123456");
        when(encryptionUtil.mask("1234567890123456")).thenReturn("**** **** **** 3456");

        CardResponse response = cardService.createCard(1L, request);

        assertNotNull(response);
        assertEquals("**** **** **** 3456", response.getMaskedCardNumber());
        verify(cardRepository).save(any(Card.class));
    }

    @Test
    void createCard_userNotFound_throwsResourceNotFound() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        CardRequest request = new CardRequest();
        request.setCardNumber("1234567890123456");

        assertThrows(ResourceNotFoundException.class, () -> cardService.createCard(99L, request));
    }

    @Test
    void blockCard_success() {
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);
        when(encryptionUtil.decrypt(any())).thenReturn("1234567890123456");
        when(encryptionUtil.mask(any())).thenReturn("**** **** **** 3456");

        CardResponse response = cardService.blockCard(1L);

        assertEquals(CardStatus.BLOCKED, activeCard.getStatus());
        assertNotNull(response);
    }

    @Test
    void blockCard_alreadyBlocked_throwsBadRequest() {
        activeCard.setStatus(CardStatus.BLOCKED);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));

        assertThrows(BadRequestException.class, () -> cardService.blockCard(1L));
    }

    @Test
    void transfer_success() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("200.00"));

        when(cardRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(secondCard));

        cardService.transfer(request, 1L);

        assertEquals(new BigDecimal("800.00"), activeCard.getBalance());
        assertEquals(new BigDecimal("700.00"), secondCard.getBalance());
        verify(cardRepository, times(2)).save(any(Card.class));
    }

    @Test
    void transfer_insufficientBalance_throwsBadRequest() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("9999.00"));

        when(cardRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(secondCard));

        assertThrows(BadRequestException.class, () -> cardService.transfer(request, 1L));
    }

    @Test
    void transfer_sameCard_throwsBadRequest() {
        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(1L);
        request.setAmount(new BigDecimal("100.00"));

        assertThrows(BadRequestException.class, () -> cardService.transfer(request, 1L));
    }

    @Test
    void transfer_sourceCardNotActive_throwsBadRequest() {
        activeCard.setStatus(CardStatus.BLOCKED);

        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("100.00"));

        when(cardRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(secondCard));

        assertThrows(BadRequestException.class, () -> cardService.transfer(request, 1L));
    }

    @Test
    void activateCard_success() {
        activeCard.setStatus(CardStatus.BLOCKED);
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);
        when(encryptionUtil.decrypt(any())).thenReturn("1234567890123456");
        when(encryptionUtil.mask(any())).thenReturn("**** **** **** 3456");

        CardResponse response = cardService.activateCard(1L);

        assertEquals(CardStatus.ACTIVE, activeCard.getStatus());
        assertNotNull(response);
    }

    @Test
    void activateCard_alreadyActive_throwsBadRequest() {
        when(cardRepository.findById(1L)).thenReturn(Optional.of(activeCard));

        assertThrows(BadRequestException.class, () -> cardService.activateCard(1L));
    }

    @Test
    void requestBlock_success() {
        when(cardRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.save(any(Card.class))).thenReturn(activeCard);
        when(encryptionUtil.decrypt(any())).thenReturn("1234567890123456");
        when(encryptionUtil.mask(any())).thenReturn("**** **** **** 3456");

        CardResponse response = cardService.requestBlock(1L, 1L);

        assertEquals(CardStatus.BLOCKED, activeCard.getStatus());
        assertNotNull(response);
    }

    @Test
    void requestBlock_cardNotFound_throwsResourceNotFound() {
        when(cardRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> cardService.requestBlock(99L, 1L));
    }

    @Test
    void transfer_targetCardNotActive_throwsBadRequest() {
        secondCard.setStatus(CardStatus.BLOCKED);

        TransferRequest request = new TransferRequest();
        request.setFromCardId(1L);
        request.setToCardId(2L);
        request.setAmount(new BigDecimal("100.00"));

        when(cardRepository.findByIdAndUserId(1L, 1L)).thenReturn(Optional.of(activeCard));
        when(cardRepository.findByIdAndUserId(2L, 1L)).thenReturn(Optional.of(secondCard));

        assertThrows(BadRequestException.class, () -> cardService.transfer(request, 1L));
    }
}
