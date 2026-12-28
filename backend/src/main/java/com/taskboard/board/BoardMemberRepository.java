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

    void deleteByBoardId(Long boardId);
}
