package com.taskboard.card;

import com.taskboard.board.BoardAccessService;
import com.taskboard.card.dto.CardResponse;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.card.dto.UpdateCardRequest;
import com.taskboard.common.exception.ResourceNotFoundException;
import com.taskboard.list.BoardList;
import com.taskboard.list.BoardListRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CardService {

    private static final long POSITION_STEP = 1000L;

    private final CardRepository cardRepository;
    private final BoardListRepository boardListRepository;
    private final BoardAccessService boardAccessService;

    @Transactional
    public CardResponse createCard(Long listId, Long userId, CreateCardRequest request) {
        BoardList list = boardListRepository.findByIdWithBoard(listId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cột"));
        boardAccessService.requireMember(list.getBoard().getId(), userId);

        long nextPosition = cardRepository.findMaxPositionByListId(listId) + POSITION_STEP;

        Card card = new Card();
        card.setList(list);
        card.setTitle(request.title());
        card.setDescription(request.description());
        card.setPosition(nextPosition);
        card.setAssignee(null);
        card.setDueDate(null);

        Card saved = cardRepository.save(card);
        return CardResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public CardResponse getCardById(Long cardId, Long userId) {
        Card card = cardRepository.findByIdWithListAndBoard(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thẻ"));
        boardAccessService.requireMember(card.getList().getBoard().getId(), userId);
        return CardResponse.from(card);
    }

    @Transactional
    public CardResponse updateCard(Long cardId, Long userId, UpdateCardRequest request) {
        Card card = cardRepository.findByIdWithListAndBoard(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thẻ"));
        boardAccessService.requireMember(card.getList().getBoard().getId(), userId);

        card.setTitle(request.title());
        card.setDescription(request.description());

        Card saved = cardRepository.saveAndFlush(card);
        return CardResponse.from(saved);
    }

    @Transactional
    public void deleteCard(Long cardId, Long userId) {
        Card card = cardRepository.findByIdWithListAndBoard(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thẻ"));
        boardAccessService.requireMember(card.getList().getBoard().getId(), userId);

        cardRepository.delete(card);
        cardRepository.flush();
    }
}
