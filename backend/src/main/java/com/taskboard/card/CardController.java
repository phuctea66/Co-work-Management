package com.taskboard.card;

import com.taskboard.card.dto.CardResponse;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.card.dto.MoveCardRequest;
import com.taskboard.card.dto.UpdateCardRequest;
import com.taskboard.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @PostMapping("/lists/{listId}/cards")
    public ResponseEntity<CardResponse> createCard(
            @PathVariable Long listId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody CreateCardRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(cardService.createCard(listId, principal.getId(), request));
    }

    @GetMapping("/cards/{cardId}")
    public ResponseEntity<CardResponse> getCardById(
            @PathVariable Long cardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(cardService.getCardById(cardId, principal.getId()));
    }

    @PutMapping("/cards/{cardId}")
    public ResponseEntity<CardResponse> updateCard(
            @PathVariable Long cardId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody UpdateCardRequest request
    ) {
        return ResponseEntity.ok(cardService.updateCard(cardId, principal.getId(), request));
    }

    @PatchMapping("/cards/{cardId}/move")
    public ResponseEntity<CardResponse> moveCard(
            @PathVariable Long cardId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody MoveCardRequest request
    ) {
        return ResponseEntity.ok(cardService.moveCard(cardId, principal.getId(), request));
    }

    @DeleteMapping("/cards/{cardId}")
    public ResponseEntity<Void> deleteCard(
            @PathVariable Long cardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        cardService.deleteCard(cardId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
