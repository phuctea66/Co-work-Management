package com.taskboard.card;

import com.taskboard.board.BoardAccessService;
import com.taskboard.board.BoardMemberRepository;
import com.taskboard.card.dto.CardResponse;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.card.dto.MoveCardRequest;
import com.taskboard.card.dto.UpdateCardRequest;
import com.taskboard.common.exception.BadRequestException;
import com.taskboard.common.exception.ResourceNotFoundException;
import com.taskboard.list.BoardList;
import com.taskboard.list.BoardListRepository;
import com.taskboard.user.User;
import com.taskboard.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CardService {

    private static final long POSITION_STEP = 1000L;
    private static final long MIN_POSITION_GAP = 2L;

    private final CardRepository cardRepository;
    private final BoardListRepository boardListRepository;
    private final BoardAccessService boardAccessService;
    private final BoardMemberRepository boardMemberRepository;
    private final UserRepository userRepository;

    @Transactional
    public CardResponse createCard(Long listId, Long userId, CreateCardRequest request) {
        BoardList list = boardListRepository.findByIdWithBoard(listId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cột"));
        Long boardId = list.getBoard().getId();
        boardAccessService.requireMember(boardId, userId);

        long nextPosition = cardRepository.findMaxPositionByListId(listId) + POSITION_STEP;

        Card card = new Card();
        card.setList(list);
        card.setTitle(request.title());
        card.setDescription(request.description());
        card.setPosition(nextPosition);
        card.setAssignee(resolveAssignee(boardId, request.assigneeId()));
        card.setDueDate(request.dueDate());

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
        Long boardId = card.getList().getBoard().getId();
        boardAccessService.requireMember(boardId, userId);

        User assignee = resolveAssignee(boardId, request.assigneeId());

        card.setTitle(request.title());
        card.setDescription(request.description());
        card.setAssignee(assignee);
        card.setDueDate(request.dueDate());

        Card saved = cardRepository.saveAndFlush(card);
        return CardResponse.from(saved);
    }

    @Transactional
    public CardResponse moveCard(Long cardId, Long userId, MoveCardRequest request) {
        Card card = cardRepository.findByIdWithListAndBoard(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thẻ"));
        BoardList targetList = boardListRepository.findByIdWithBoard(request.targetListId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cột đích"));

        Long sourceBoardId = card.getList().getBoard().getId();
        Long targetBoardId = targetList.getBoard().getId();
        boardAccessService.requireMember(sourceBoardId, userId);

        if (!sourceBoardId.equals(targetBoardId)) {
            boardAccessService.requireMember(targetBoardId, userId);
            throw new BadRequestException("Không thể di chuyển thẻ sang cột thuộc bảng khác");
        }

        List<Card> orderedTargetCards = cardRepository.findAllByListIdOrderByPositionAscIdAsc(targetList.getId());
        boolean sameList = card.getList().getId().equals(targetList.getId());
        int currentIndex = -1;
        List<Card> siblings = new ArrayList<>();

        for (int i = 0; i < orderedTargetCards.size(); i++) {
            Card item = orderedTargetCards.get(i);
            if (item.getId().equals(card.getId())) {
                currentIndex = i;
            } else {
                siblings.add(item);
            }
        }

        int targetIndex = Math.min(request.targetIndex(), siblings.size());
        if (sameList && currentIndex == targetIndex) {
            return CardResponse.from(card);
        }

        if (siblings.isEmpty()) {
            card.setList(targetList);
            card.setPosition(POSITION_STEP);
            cardRepository.saveAndFlush(card);
        } else if (targetIndex == 0) {
            long nextPos = siblings.get(0).getPosition();
            if (nextPos < MIN_POSITION_GAP) {
                rebalanceTargetList(targetList, siblings, card, 0);
            } else {
                card.setList(targetList);
                card.setPosition(nextPos / 2L);
                cardRepository.saveAndFlush(card);
            }
        } else if (targetIndex == siblings.size()) {
            long prevPos = siblings.get(siblings.size() - 1).getPosition();
            if (prevPos > Long.MAX_VALUE - POSITION_STEP) {
                rebalanceTargetList(targetList, siblings, card, siblings.size());
            } else {
                card.setList(targetList);
                card.setPosition(prevPos + POSITION_STEP);
                cardRepository.saveAndFlush(card);
            }
        } else {
            long prevPos = siblings.get(targetIndex - 1).getPosition();
            long nextPos = siblings.get(targetIndex).getPosition();
            long gap = nextPos - prevPos;
            if (gap < MIN_POSITION_GAP) {
                rebalanceTargetList(targetList, siblings, card, targetIndex);
            } else {
                card.setList(targetList);
                card.setPosition(prevPos + (gap / 2L));
                cardRepository.saveAndFlush(card);
            }
        }

        return CardResponse.from(card);
    }

    @Transactional
    public void deleteCard(Long cardId, Long userId) {
        Card card = cardRepository.findByIdWithListAndBoard(cardId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thẻ"));
        boardAccessService.requireMember(card.getList().getBoard().getId(), userId);

        cardRepository.delete(card);
        cardRepository.flush();
    }

    private void rebalanceTargetList(BoardList targetList, List<Card> siblings, Card movedCard, int targetIndex) {
        movedCard.setList(targetList);
        List<Card> reordered = new ArrayList<>(siblings);
        reordered.add(targetIndex, movedCard);
        for (int i = 0; i < reordered.size(); i++) {
            reordered.get(i).setPosition((i + 1L) * POSITION_STEP);
        }
        cardRepository.saveAllAndFlush(reordered);
    }

    private User resolveAssignee(Long boardId, Long assigneeId) {
        if (assigneeId == null) {
            return null;
        }
        if (!boardMemberRepository.existsByBoardIdAndUserId(boardId, assigneeId)) {
            throw new BadRequestException("Người được giao việc phải là thành viên của bảng");
        }
        return userRepository.getReferenceById(assigneeId);
    }
}
