package com.taskboard.board;

import com.taskboard.board.dto.AddBoardMemberRequest;
import com.taskboard.board.dto.BoardMemberResponse;
import com.taskboard.board.dto.UpdateBoardMemberRoleRequest;
import com.taskboard.card.CardRepository;
import com.taskboard.common.exception.BadRequestException;
import com.taskboard.common.exception.ConflictException;
import com.taskboard.common.exception.ForbiddenException;
import com.taskboard.common.exception.ResourceNotFoundException;
import com.taskboard.user.User;
import com.taskboard.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BoardMemberService {

    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final BoardAccessService boardAccessService;
    private final UserRepository userRepository;
    private final CardRepository cardRepository;

    @Transactional(readOnly = true)
    public List<BoardMemberResponse> getMembers(Long boardId, Long currentUserId) {
        boardAccessService.requireMember(boardId, currentUserId);
        return boardMemberRepository.findAllByBoardIdWithUser(boardId)
                .stream()
                .map(BoardMemberResponse::from)
                .toList();
    }

    @Transactional
    public BoardMemberResponse addMember(Long boardId, Long currentUserId, AddBoardMemberRequest request) {
        boardAccessService.requireOwner(boardId, currentUserId);

        User targetUser = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với email này"));

        if (boardMemberRepository.existsByBoardIdAndUserId(boardId, targetUser.getId())) {
            throw new ConflictException("Người dùng này đã là thành viên của bảng");
        }

        BoardMember member = new BoardMember();
        member.setBoard(boardRepository.getReferenceById(boardId));
        member.setUser(targetUser);
        member.setRole(request.role() != null ? request.role() : BoardRole.MEMBER);

        BoardMember saved = boardMemberRepository.saveAndFlush(member);
        return BoardMemberResponse.from(saved);
    }

    @Transactional
    public BoardMemberResponse updateMemberRole(
            Long boardId,
            Long targetUserId,
            Long currentUserId,
            UpdateBoardMemberRoleRequest request
    ) {
        boardAccessService.requireOwner(boardId, currentUserId);

        BoardMember targetMember = boardMemberRepository.findByBoardIdAndUserId(boardId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong bảng"));

        if (targetMember.getRole() == BoardRole.OWNER && request.role() == BoardRole.MEMBER) {
            if (boardMemberRepository.countByBoardIdAndRole(boardId, BoardRole.OWNER) <= 1) {
                throw new BadRequestException("Bảng phải có ít nhất một chủ sở hữu (OWNER)");
            }
            syncBoardOwnerIfNeeded(targetMember.getBoard(), targetUserId);
        }

        targetMember.setRole(request.role());
        BoardMember saved = boardMemberRepository.saveAndFlush(targetMember);
        return BoardMemberResponse.from(saved);
    }

    @Transactional
    public void removeMember(Long boardId, Long targetUserId, Long currentUserId) {
        BoardMember actor = boardAccessService.requireMember(boardId, currentUserId);

        if (!currentUserId.equals(targetUserId) && actor.getRole() != BoardRole.OWNER) {
            throw new ForbiddenException("Chỉ chủ sở hữu mới có quyền xóa thành viên khác");
        }

        BoardMember targetMember = boardMemberRepository.findByBoardIdAndUserId(boardId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong bảng"));

        if (targetMember.getRole() == BoardRole.OWNER) {
            if (boardMemberRepository.countByBoardIdAndRole(boardId, BoardRole.OWNER) <= 1) {
                throw new BadRequestException("Không thể xóa chủ sở hữu duy nhất của bảng");
            }
            syncBoardOwnerIfNeeded(targetMember.getBoard(), targetUserId);
        }

        boardMemberRepository.delete(targetMember);
        boardMemberRepository.flush();
        cardRepository.clearAssigneeByBoardIdAndUserId(boardId, targetUserId);
    }

    private void syncBoardOwnerIfNeeded(Board board, Long leavingOwnerId) {
        if (!board.getOwner().getId().equals(leavingOwnerId)) {
            return;
        }

        BoardMember replacementOwner = boardMemberRepository
                .findAllByBoardIdAndRole(board.getId(), BoardRole.OWNER)
                .stream()
                .filter(member -> !member.getUser().getId().equals(leavingOwnerId))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Bảng phải có ít nhất một chủ sở hữu (OWNER)"));

        board.setOwner(replacementOwner.getUser());
        boardRepository.saveAndFlush(board);
    }
}
