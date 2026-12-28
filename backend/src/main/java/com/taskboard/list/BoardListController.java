package com.taskboard.list;

import com.taskboard.list.dto.CreateListRequest;
import com.taskboard.list.dto.ListResponse;
import com.taskboard.list.dto.ListWithCardsResponse;
import com.taskboard.list.dto.UpdateListRequest;
import com.taskboard.security.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class BoardListController {

    private final BoardListService boardListService;

    @GetMapping("/boards/{boardId}/lists")
    public ResponseEntity<List<ListWithCardsResponse>> getBoardLists(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(boardListService.getBoardLists(boardId, principal.getId()));
    }

    @PostMapping("/boards/{boardId}/lists")
    public ResponseEntity<ListResponse> createList(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody CreateListRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boardListService.createList(boardId, principal.getId(), request));
    }

    @PutMapping("/lists/{listId}")
    public ResponseEntity<ListResponse> updateList(
            @PathVariable Long listId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody UpdateListRequest request
    ) {
        return ResponseEntity.ok(boardListService.updateList(listId, principal.getId(), request));
    }

    @DeleteMapping("/lists/{listId}")
    public ResponseEntity<Void> deleteList(
            @PathVariable Long listId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        boardListService.deleteList(listId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
