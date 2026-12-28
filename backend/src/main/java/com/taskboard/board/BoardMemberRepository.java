package com.taskboard.board;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardMemberRepository extends JpaRepository<BoardMember, Long> {

    Optional<BoardMember> findByBoardIdAndUserId(Long boardId, Long userId);

    @Query("SELECT bm FROM BoardMember bm JOIN FETCH bm.board b WHERE bm.user.id = :userId ORDER BY b.createdAt DESC, b.id DESC")
    List<BoardMember> findAllByUserIdWithBoard(@Param("userId") Long userId);

    @Query("SELECT bm FROM BoardMember bm JOIN FETCH bm.user u WHERE bm.board.id = :boardId ORDER BY CASE WHEN bm.role = com.taskboard.board.BoardRole.OWNER THEN 0 ELSE 1 END, bm.joinedAt ASC, bm.id ASC")
    List<BoardMember> findAllByBoardIdWithUser(@Param("boardId") Long boardId);

    boolean existsByBoardIdAndUserId(Long boardId, Long userId);

    long countByBoardIdAndRole(Long boardId, BoardRole role);

    List<BoardMember> findAllByBoardIdAndRole(Long boardId, BoardRole role);

    void deleteByBoardId(Long boardId);
}
