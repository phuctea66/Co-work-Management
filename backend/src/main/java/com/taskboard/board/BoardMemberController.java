package com.taskboard.board;

import com.taskboard.board.dto.AddBoardMemberRequest;
import com.taskboard.board.dto.BoardMemberResponse;
import com.taskboard.board.dto.UpdateBoardMemberRoleRequest;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/boards/{boardId}/members")
@RequiredArgsConstructor
public class BoardMemberController {

    private final BoardMemberService boardMemberService;

    @GetMapping
    public ResponseEntity<List<BoardMemberResponse>> getMembers(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        return ResponseEntity.ok(boardMemberService.getMembers(boardId, principal.getId()));
    }

    @PostMapping
    public ResponseEntity<BoardMemberResponse> addMember(
            @PathVariable Long boardId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody AddBoardMemberRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(boardMemberService.addMember(boardId, principal.getId(), request));
    }

    @PatchMapping("/{userId}")
    public ResponseEntity<BoardMemberResponse> updateMemberRole(
            @PathVariable Long boardId,
            @PathVariable Long userId,
            @AuthenticationPrincipal CustomUserDetails principal,
            @Valid @RequestBody UpdateBoardMemberRoleRequest request
    ) {
        return ResponseEntity.ok(
                boardMemberService.updateMemberRole(boardId, userId, principal.getId(), request)
        );
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> removeMember(
            @PathVariable Long boardId,
            @PathVariable Long userId,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        boardMemberService.removeMember(boardId, userId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
