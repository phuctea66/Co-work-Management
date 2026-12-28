package com.taskboard.board;

import com.taskboard.common.exception.ForbiddenException;
import com.taskboard.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BoardAccessService {

    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;

    public BoardMember requireMember(Long boardId, Long userId) {
        if (!boardRepository.existsById(boardId)) {
            throw new ResourceNotFoundException("Không tìm thấy bảng");
        }
        return boardMemberRepository.findByBoardIdAndUserId(boardId, userId)
                .orElseThrow(() -> new ForbiddenException("Bạn không có quyền truy cập bảng này"));
    }

    public BoardMember requireOwner(Long boardId, Long userId) {
        BoardMember member = requireMember(boardId, userId);
        if (member.getRole() != BoardRole.OWNER) {
            throw new ForbiddenException("Chỉ chủ sở hữu mới có quyền thực hiện thao tác này");
        }
        return member;
    }
}
