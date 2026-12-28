package com.taskboard.list;

import com.taskboard.board.BoardAccessService;
import com.taskboard.board.BoardMember;
import com.taskboard.card.Card;
import com.taskboard.card.CardRepository;
import com.taskboard.card.dto.CardResponse;
import com.taskboard.common.exception.ResourceNotFoundException;
import com.taskboard.list.dto.CreateListRequest;
import com.taskboard.list.dto.ListResponse;
import com.taskboard.list.dto.ListWithCardsResponse;
import com.taskboard.list.dto.UpdateListRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BoardListService {

    private static final long POSITION_STEP = 1000L;

    private final BoardListRepository boardListRepository;
    private final CardRepository cardRepository;
    private final BoardAccessService boardAccessService;

    @Transactional(readOnly = true)
    public List<ListWithCardsResponse> getBoardLists(Long boardId, Long userId) {
        boardAccessService.requireMember(boardId, userId);

        List<BoardList> lists = boardListRepository.findAllByBoardIdOrderByPositionAscIdAsc(boardId);
        if (lists.isEmpty()) {
            return List.of();
        }

        List<Long> listIds = lists.stream()
                .map(BoardList::getId)
                .toList();

        List<Card> cards = cardRepository.findAllByListIdInOrderByPositionAscIdAsc(listIds);
        Map<Long, List<CardResponse>> cardsByListId = new LinkedHashMap<>();
        for (Card card : cards) {
            Long cardListId = card.getList().getId();
            cardsByListId.computeIfAbsent(cardListId, ignored -> new ArrayList<>())
                    .add(CardResponse.from(card));
        }

        return lists.stream()
                .map(list -> ListWithCardsResponse.from(
                        list,
                        cardsByListId.getOrDefault(list.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public ListResponse createList(Long boardId, Long userId, CreateListRequest request) {
        BoardMember member = boardAccessService.requireMember(boardId, userId);
        long nextPosition = boardListRepository.findMaxPositionByBoardId(boardId) + POSITION_STEP;

        BoardList list = new BoardList();
        list.setBoard(member.getBoard());
        list.setTitle(request.title());
        list.setPosition(nextPosition);

        BoardList saved = boardListRepository.save(list);
        return ListResponse.from(saved);
    }

    @Transactional
    public ListResponse updateList(Long listId, Long userId, UpdateListRequest request) {
        BoardList list = boardListRepository.findByIdWithBoard(listId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cột"));
        boardAccessService.requireMember(list.getBoard().getId(), userId);

        list.setTitle(request.title());
        BoardList saved = boardListRepository.saveAndFlush(list);
        return ListResponse.from(saved);
    }

    @Transactional
    public void deleteList(Long listId, Long userId) {
        BoardList list = boardListRepository.findByIdWithBoard(listId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cột"));
        boardAccessService.requireMember(list.getBoard().getId(), userId);

        cardRepository.deleteByListId(listId);
        cardRepository.flush();
        boardListRepository.delete(list);
        boardListRepository.flush();
    }
}
