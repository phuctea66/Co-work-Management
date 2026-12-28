package com.taskboard.board;

import com.taskboard.board.dto.BoardResponse;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.board.dto.UpdateBoardRequest;
import com.taskboard.common.exception.UnauthorizedException;
import com.taskboard.user.User;
import com.taskboard.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BoardService {

    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final BoardAccessService boardAccessService;
    private final UserRepository userRepository;

    @Transactional
    public BoardResponse createBoard(Long userId, CreateBoardRequest request) {
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Tài khoản không tồn tại"));

        Board board = new Board();
        board.setTitle(request.title());
        board.setDescription(request.description());
        board.setOwner(owner);
        Board savedBoard = boardRepository.save(board);

        BoardMember member = new BoardMember();
        member.setBoard(savedBoard);
        member.setUser(owner);
        member.setRole(BoardRole.OWNER);
        boardMemberRepository.save(member);

        return BoardResponse.from(savedBoard, BoardRole.OWNER);
    }

    @Transactional(readOnly = true)
    public List<BoardResponse> getMyBoards(Long userId) {
        return boardMemberRepository.findAllByUserIdWithBoard(userId)
                .stream()
                .map(member -> BoardResponse.from(member.getBoard(), member.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public BoardResponse getBoardById(Long boardId, Long userId) {
        BoardMember member = boardAccessService.requireMember(boardId, userId);
        return BoardResponse.from(member.getBoard(), member.getRole());
    }

    @Transactional
    public BoardResponse updateBoard(Long boardId, Long userId, UpdateBoardRequest request) {
        BoardMember member = boardAccessService.requireMember(boardId, userId);
        Board board = member.getBoard();
        board.setTitle(request.title());
        board.setDescription(request.description());
        Board savedBoard = boardRepository.saveAndFlush(board);
        return BoardResponse.from(savedBoard, member.getRole());
    }

    @Transactional
    public void deleteBoard(Long boardId, Long userId) {
        BoardMember ownerMember = boardAccessService.requireOwner(boardId, userId);
        Board board = ownerMember.getBoard();
        boardMemberRepository.deleteByBoardId(boardId);
        boardMemberRepository.flush();
        boardRepository.delete(board);
    }
}
