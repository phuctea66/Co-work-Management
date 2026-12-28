package com.taskboard.card;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {

    List<Card> findAllByListIdOrderByPositionAscIdAsc(Long listId);

    List<Card> findAllByListIdInOrderByPositionAscIdAsc(Collection<Long> listIds);

    @Query("SELECT COALESCE(MAX(c.position), 0) FROM Card c WHERE c.list.id = :listId")
    long findMaxPositionByListId(@Param("listId") Long listId);

    @Query("SELECT c FROM Card c JOIN FETCH c.list l JOIN FETCH l.board WHERE c.id = :cardId")
    Optional<Card> findByIdWithListAndBoard(@Param("cardId") Long cardId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Card c SET c.assignee = null WHERE c.assignee.id = :userId AND c.list.id IN (SELECT l.id FROM BoardList l WHERE l.board.id = :boardId)")
    int clearAssigneeByBoardIdAndUserId(@Param("boardId") Long boardId, @Param("userId") Long userId);

    void deleteByListId(Long listId);
}
