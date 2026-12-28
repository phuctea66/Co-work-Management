package com.taskboard.list;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BoardListRepository extends JpaRepository<BoardList, Long> {

    List<BoardList> findAllByBoardIdOrderByPositionAscIdAsc(Long boardId);

    @Query("SELECT COALESCE(MAX(l.position), 0) FROM BoardList l WHERE l.board.id = :boardId")
    long findMaxPositionByBoardId(@Param("boardId") Long boardId);

    @Query("SELECT l FROM BoardList l JOIN FETCH l.board WHERE l.id = :listId")
    Optional<BoardList> findByIdWithBoard(@Param("listId") Long listId);
}
