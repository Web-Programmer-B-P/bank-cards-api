package com.example.bankcards.service;

import com.example.bankcards.dto.card.CardRequest;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.dto.card.TransferRequest;
import com.example.bankcards.entity.Card;
import com.example.bankcards.entity.CardStatus;
import com.example.bankcards.entity.User;
import com.example.bankcards.exception.BadRequestException;
import com.example.bankcards.exception.ResourceNotFoundException;
import com.example.bankcards.repository.CardRepository;
import com.example.bankcards.repository.UserRepository;
import com.example.bankcards.util.CardEncryptionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class CardService {

    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final CardEncryptionUtil encryptionUtil;

    // ADMIN — создать карту
    @Transactional
    public CardResponse createCard(Long userId, CardRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        String encrypted = encryptionUtil.encrypt(request.getCardNumber());

        if (cardRepository.existsByCardNumberEncrypted(encrypted)) {
            throw new BadRequestException("Card with this number already exists");
        }

        Card card = Card.builder()
                .cardNumberEncrypted(encrypted)
                .cardHolderName(request.getCardHolderName())
                .expiryDate(request.getExpiryDate())
                .status(CardStatus.ACTIVE)
                .balance(BigDecimal.ZERO)
                .user(user)
                .build();

        return toResponse(cardRepository.save(card));
    }

    // ADMIN — все карты
    public Page<CardResponse> getAllCards(Pageable pageable) {
        return cardRepository.findAll(pageable).map(this::toResponse);
    }

    // ADMIN — заблокировать карту
    @Transactional
    public CardResponse blockCard(Long cardId) {
        Card card = getCardById(cardId);
        if (card.getStatus() == CardStatus.BLOCKED) {
            throw new BadRequestException("Card is already blocked");
        }
        card.setStatus(CardStatus.BLOCKED);
        return toResponse(cardRepository.save(card));
    }

    // ADMIN — активировать карту
    @Transactional
    public CardResponse activateCard(Long cardId) {
        Card card = getCardById(cardId);
        if (card.getStatus() == CardStatus.ACTIVE) {
            throw new BadRequestException("Card is already active");
        }
        card.setStatus(CardStatus.ACTIVE);
        return toResponse(cardRepository.save(card));
    }

    // ADMIN — удалить карту
    @Transactional
    public void deleteCard(Long cardId) {
        if (!cardRepository.existsById(cardId)) {
            throw new ResourceNotFoundException("Card not found with id: " + cardId);
        }
        cardRepository.deleteById(cardId);
    }

    // USER — свои карты с фильтрацией
    public Page<CardResponse> getUserCards(Long userId, CardStatus status, Pageable pageable) {
        if (status != null) {
            return cardRepository.findByUserIdAndStatus(userId, status, pageable).map(this::toResponse);
        }
        return cardRepository.findByUserId(userId, pageable).map(this::toResponse);
    }

    // USER — запросить блокировку своей карты
    @Transactional
    public CardResponse requestBlock(Long cardId, Long userId) {
        Card card = cardRepository.findByIdAndUserId(cardId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found"));
        if (card.getStatus() == CardStatus.BLOCKED) {
            throw new BadRequestException("Card is already blocked");
        }
        card.setStatus(CardStatus.BLOCKED);
        return toResponse(cardRepository.save(card));
    }

    // USER — перевод между своими картами
    @Transactional
    public void transfer(TransferRequest request, Long userId) {
        if (request.getFromCardId().equals(request.getToCardId())) {
            throw new BadRequestException("Cannot transfer to the same card");
        }

        Card from = cardRepository.findByIdAndUserId(request.getFromCardId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Source card not found"));

        Card to = cardRepository.findByIdAndUserId(request.getToCardId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Target card not found"));

        if (from.getStatus() != CardStatus.ACTIVE) {
            throw new BadRequestException("Source card is not active");
        }
        if (to.getStatus() != CardStatus.ACTIVE) {
            throw new BadRequestException("Target card is not active");
        }
        if (from.getBalance().compareTo(request.getAmount()) < 0) {
            throw new BadRequestException("Insufficient balance");
        }

        from.setBalance(from.getBalance().subtract(request.getAmount()));
        to.setBalance(to.getBalance().add(request.getAmount()));

        cardRepository.save(from);
        cardRepository.save(to);
    }

    private Card getCardById(Long cardId) {
        return cardRepository.findById(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Card not found with id: " + cardId));
    }

    public CardResponse toResponse(Card card) {
        String decrypted = encryptionUtil.decrypt(card.getCardNumberEncrypted());
        CardResponse response = new CardResponse();
        response.setId(card.getId());
        response.setMaskedCardNumber(encryptionUtil.mask(decrypted));
        response.setCardHolderName(card.getCardHolderName());
        response.setExpiryDate(card.getExpiryDate());
        response.setStatus(card.getStatus());
        response.setBalance(card.getBalance());
        response.setUserId(card.getUser().getId());
        return response;
    }
}
