package com.taskboard.card;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskboard.auth.dto.RegisterRequest;
import com.taskboard.board.Board;
import com.taskboard.board.BoardMember;
import com.taskboard.board.BoardMemberRepository;
import com.taskboard.board.BoardRepository;
import com.taskboard.board.BoardRole;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.card.dto.MoveCardRequest;
import com.taskboard.list.dto.CreateListRequest;
import com.taskboard.user.User;
import com.taskboard.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestConstructor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class CardMoveIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final CardRepository cardRepository;
    private final UserRepository userRepository;

    CardMoveIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            BoardRepository boardRepository,
            BoardMemberRepository boardMemberRepository,
            CardRepository cardRepository,
            UserRepository userRepository
    ) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.boardRepository = boardRepository;
        this.boardMemberRepository = boardMemberRepository;
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
    }

    @Test
    void moveWithoutTokenReturns401() throws Exception {
        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":1,\"targetIndex\":0}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @Test
    void moveInvalidInputAndTypeMismatchReturn400() throws Exception {
        TestUser alice = registerUser("alice.move400@example.com", "Alice Nguyen");

        mockMvc.perform(patch("/api/cards/1/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetIndex\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.targetListId").exists());

        mockMvc.perform(patch("/api/cards/1/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.targetIndex").exists());

        mockMvc.perform(patch("/api/cards/1/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":1,\"targetIndex\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.targetIndex").exists());

        mockMvc.perform(patch("/api/cards/abc/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":1,\"targetIndex\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void moveNonExistentCardOrTargetListReturns404() throws Exception {
        TestUser alice = registerUser("alice.move404@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Board 404");
        Long listId = createList(alice.token(), boardId, "Todo");
        Long cardId = createCard(alice.token(), listId, "Card 1");

        mockMvc.perform(patch("/api/cards/999999/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 0))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(patch("/api/cards/" + cardId + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(999999L, 0))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void outsiderCannotMoveCardOrMoveIntoOtherUsersBoardReturns403() throws Exception {
        TestUser alice = registerUser("alice.movesec@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.movesec@example.com", "Bob Tran");

        Long aliceBoardId = createBoard(alice.token(), "Alice Board");
        Long aliceListId = createList(alice.token(), aliceBoardId, "Alice Todo");
        Long aliceCardId = createCard(alice.token(), aliceListId, "Alice Card");

        Long bobBoardId = createBoard(bob.token(), "Bob Board");
        Long bobListId = createList(bob.token(), bobBoardId, "Bob Todo");
        Long bobCardId = createCard(bob.token(), bobListId, "Bob Card");

        // Bob tries to move Alice's card -> 403
        mockMvc.perform(patch("/api/cards/" + aliceCardId + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(aliceListId, 0))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Bob tries to move his own card into Alice's list -> 403
        mockMvc.perform(patch("/api/cards/" + bobCardId + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(aliceListId, 0))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        Card aliceCard = cardRepository.findById(aliceCardId).orElseThrow();
        assertThat(aliceCard.getList().getId()).isEqualTo(aliceListId);
        assertThat(aliceCard.getPosition()).isEqualTo(1000L);

        Card bobCard = cardRepository.findById(bobCardId).orElseThrow();
        assertThat(bobCard.getList().getId()).isEqualTo(bobListId);
        assertThat(bobCard.getPosition()).isEqualTo(1000L);
    }

    @Test
    void moveCardAcrossTwoBoardsOfSameUserReturns400() throws Exception {
        TestUser alice = registerUser("alice.crossboard@example.com", "Alice Nguyen");

        Long board1Id = createBoard(alice.token(), "Board 1");
        Long list1Id = createList(alice.token(), board1Id, "List 1");
        Long card1Id = createCard(alice.token(), list1Id, "Card 1");

        Long board2Id = createBoard(alice.token(), "Board 2");
        Long list2Id = createList(alice.token(), board2Id, "List 2");

        mockMvc.perform(patch("/api/cards/" + card1Id + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(list2Id, 0))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        Card unchanged = cardRepository.findById(card1Id).orElseThrow();
        assertThat(unchanged.getList().getId()).isEqualTo(list1Id);
        assertThat(unchanged.getPosition()).isEqualTo(1000L);
    }

    @Test
    void moveWithinSameListTopMiddleEndClampAndNoOp() throws Exception {
        TestUser alice = registerUser("alice.samelist@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Same List Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        Long c1 = createCard(alice.token(), listId, "C1"); // 1000
        Long c2 = createCard(alice.token(), listId, "C2"); // 2000
        Long c3 = createCard(alice.token(), listId, "C3"); // 3000

        // No-op: move C2 back to index 1 -> position stays 2000
        mockMvc.perform(patch("/api/cards/" + c2 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(2000));

        // Move C3 to middle (index 1 between C1=1000 and C2=2000) -> 1500; neighbors unchanged
        mockMvc.perform(patch("/api/cards/" + c3 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1500));

        assertThat(cardRepository.findById(c1).orElseThrow().getPosition()).isEqualTo(1000L);
        assertThat(cardRepository.findById(c2).orElseThrow().getPosition()).isEqualTo(2000L);

        // Move C2 to top (index 0 before C1=1000) -> 500
        mockMvc.perform(patch("/api/cards/" + c2 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(500));

        // Move C2 to end with clamped index 99 (after C3=1500) -> 2500
        mockMvc.perform(patch("/api/cards/" + c2 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 99))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(2500));

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cards[0].id").value(c1))
                .andExpect(jsonPath("$[0].cards[0].position").value(1000))
                .andExpect(jsonPath("$[0].cards[1].id").value(c3))
                .andExpect(jsonPath("$[0].cards[1].position").value(1500))
                .andExpect(jsonPath("$[0].cards[2].id").value(c2))
                .andExpect(jsonPath("$[0].cards[2].position").value(2500));
    }

    @Test
    void moveAcrossListsEmptyAndMiddleAndMemberAllowed() throws Exception {
        TestUser alice = registerUser("alice.acrosslist@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.acrosslist@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Cross List Board");
        addMember(boardId, bob.userId(), BoardRole.MEMBER);

        Long todoId = createList(alice.token(), boardId, "Todo");
        Long doingId = createList(alice.token(), boardId, "Doing");

        Long c1 = createCard(alice.token(), todoId, "C1"); // 1000
        Long c2 = createCard(alice.token(), todoId, "C2"); // 2000
        Long c3 = createCard(alice.token(), todoId, "C3"); // 3000

        // Move C1 into empty Doing list -> position 1000
        mockMvc.perform(patch("/api/cards/" + c1 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(doingId, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listId").value(doingId))
                .andExpect(jsonPath("$.position").value(1000));

        // Add C4 into Doing -> position 2000
        Long c4 = createCard(alice.token(), doingId, "C4");

        // MEMBER Bob moves C2 between C1(1000) and C4(2000) in Doing -> position 1500
        mockMvc.perform(patch("/api/cards/" + c2 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(doingId, 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listId").value(doingId))
                .andExpect(jsonPath("$.position").value(1500));

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cards.length()").value(1))
                .andExpect(jsonPath("$[0].cards[0].id").value(c3))
                .andExpect(jsonPath("$[1].cards.length()").value(3))
                .andExpect(jsonPath("$[1].cards[0].id").value(c1))
                .andExpect(jsonPath("$[1].cards[0].position").value(1000))
                .andExpect(jsonPath("$[1].cards[1].id").value(c2))
                .andExpect(jsonPath("$[1].cards[1].position").value(1500))
                .andExpect(jsonPath("$[1].cards[2].id").value(c4))
                .andExpect(jsonPath("$[1].cards[2].position").value(2000));
    }

    @Test
    void rebalanceWhenGapBetweenNeighborsLessThan2() throws Exception {
        TestUser alice = registerUser("alice.rebalmid@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Rebalance Middle Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        Long c1 = createCard(alice.token(), listId, "C1");
        Long c2 = createCard(alice.token(), listId, "C2");
        Long c3 = createCard(alice.token(), listId, "C3");

        Card card1 = cardRepository.findById(c1).orElseThrow();
        Card card2 = cardRepository.findById(c2).orElseThrow();
        card1.setPosition(1000L);
        card2.setPosition(1001L);
        cardRepository.saveAndFlush(card1);
        cardRepository.saveAndFlush(card2);

        // Insert C3 between C1(1000) and C2(1001): gap = 1 < 2 -> rebalance to 1000, 2000, 3000
        mockMvc.perform(patch("/api/cards/" + c3 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(2000));

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cards[0].id").value(c1))
                .andExpect(jsonPath("$[0].cards[0].position").value(1000))
                .andExpect(jsonPath("$[0].cards[1].id").value(c3))
                .andExpect(jsonPath("$[0].cards[1].position").value(2000))
                .andExpect(jsonPath("$[0].cards[2].id").value(c2))
                .andExpect(jsonPath("$[0].cards[2].position").value(3000));
    }

    @Test
    void rebalanceWhenInsertingAtTopWithFirstPositionLessThan2() throws Exception {
        TestUser alice = registerUser("alice.rebaltop@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Rebalance Top Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        Long c1 = createCard(alice.token(), listId, "C1");
        Long c2 = createCard(alice.token(), listId, "C2");

        Card card1 = cardRepository.findById(c1).orElseThrow();
        card1.setPosition(1L);
        cardRepository.saveAndFlush(card1);

        // Insert C2 at index 0 before C1(1): nextPos < 2 -> rebalance to C2(1000), C1(2000)
        mockMvc.perform(patch("/api/cards/" + c2 + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(listId, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1000));

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cards[0].id").value(c2))
                .andExpect(jsonPath("$[0].cards[0].position").value(1000))
                .andExpect(jsonPath("$[0].cards[1].id").value(c1))
                .andExpect(jsonPath("$[0].cards[1].position").value(2000));
    }

    private TestUser registerUser(String email, String fullName) throws Exception {
        RegisterRequest request = new RegisterRequest(email, "Password123", fullName);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new TestUser(json.get("user").get("id").asLong(), json.get("accessToken").asText());
    }

    private Long createBoard(String token, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBoardRequest(title, null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createList(String token, Long boardId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateListRequest(title))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private Long createCard(String token, Long listId, String title) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest(title, null))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void addMember(Long boardId, Long userId, BoardRole role) {
        Board board = boardRepository.findById(boardId).orElseThrow();
        User user = userRepository.findById(userId).orElseThrow();
        BoardMember member = new BoardMember();
        member.setBoard(board);
        member.setUser(user);
        member.setRole(role);
        boardMemberRepository.saveAndFlush(member);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestUser(Long userId, String token) {
    }
}
