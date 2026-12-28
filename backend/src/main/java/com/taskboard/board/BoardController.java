package com.taskboard.board;

import com.taskboard.board.dto.BoardResponse;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.board.dto.UpdateBoardRequest;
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
@RequestMapping("/api/boards")
@RequiredArgsConstructor
public class BoardController {

    private final BoardService boardService;

    @PostMapping
    public ResponseEntity<BoardResponse> createBoard(
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody CreateBoardRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boardService.createBoard(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<List<BoardResponse>> getMyBoards(
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(boardService.getMyBoards(principal.getId()));
    }

    @GetMapping("/{boardId}")
    public ResponseEntity<BoardResponse> getBoardById(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(boardService.getBoardById(boardId, principal.getId()));
    }

    @PutMapping("/{boardId}")
    public ResponseEntity<BoardResponse> updateBoard(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody UpdateBoardRequest request
    ) {
        return ResponseEntity.ok(boardService.updateBoard(boardId, principal.getId(), request));
    }

    @DeleteMapping("/{boardId}")
    public ResponseEntity<Void> deleteBoard(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        boardService.deleteBoard(boardId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
