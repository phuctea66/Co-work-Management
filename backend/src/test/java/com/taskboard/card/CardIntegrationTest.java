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
import com.taskboard.card.dto.UpdateCardRequest;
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

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class CardIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final CardRepository cardRepository;
    private final UserRepository userRepository;

    CardIntegrationTest(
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
    void cardEndpointsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Card\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/cards/1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/cards/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/cards/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createTwoCardsAssignsPositionsAndNormalizesFields() throws Exception {
        TestUser alice = registerUser("alice.cardcreate@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Card Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  First Card  \",\"description\":\"   \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listId").value(listId))
                .andExpect(jsonPath("$.title").value("First Card"))
                .andExpect(jsonPath("$.description").isEmpty())
                .andExpect(jsonPath("$.position").value(1000))
                .andExpect(jsonPath("$.assigneeId").isEmpty())
                .andExpect(jsonPath("$.dueDate").isEmpty())
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists());

        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest("Second Card", "Details"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(2000))
                .andExpect(jsonPath("$.description").value("Details"));
    }

    @Test
    void getUpdateAndDeleteCardSuccessfully() throws Exception {
        TestUser alice = registerUser("alice.cardcrud@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "CRUD Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        MvcResult created = mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest("Initial", "Init desc"))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(created.getResponse().getContentAsString());
        Long cardId = createdJson.get("id").asLong();
        Instant initialUpdatedAt = Instant.parse(createdJson.get("updatedAt").asText());

        mockMvc.perform(get("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(cardId))
                .andExpect(jsonPath("$.title").value("Initial"))
                .andExpect(jsonPath("$.description").value("Init desc"));

        MvcResult updated = mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCardRequest("  Updated Card  ", "  New Desc  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated Card"))
                .andExpect(jsonPath("$.description").value("New Desc"))
                .andReturn();

        Instant newUpdatedAt = Instant.parse(
                objectMapper.readTree(updated.getResponse().getContentAsString()).get("updatedAt").asText()
        );
        assertThat(newUpdatedAt).isAfterOrEqualTo(initialUpdatedAt);

        mockMvc.perform(delete("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNoContent());

        assertThat(cardRepository.existsById(cardId)).isFalse();

        mockMvc.perform(get("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void invalidCardInputAndTypeMismatchReturn400() throws Exception {
        TestUser alice = registerUser("alice.card400@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Validation Board");
        Long listId = createList(alice.token(), boardId, "Todo");

        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \",\"description\":\"ok\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        String tooLongTitle = "a".repeat(201);
        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest(tooLongTitle, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        String tooLongDesc = "d".repeat(10001);
        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest("Valid", tooLongDesc))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.description").exists());

        mockMvc.perform(get("/api/cards/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nonExistentListOrCardReturns404() throws Exception {
        TestUser alice = registerUser("alice.card404@example.com", "Alice Nguyen");

        mockMvc.perform(post("/api/lists/999999/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Ghost\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(get("/api/cards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(put("/api/cards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/cards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void nonMemberIsForbiddenOnAllCardOperations() throws Exception {
        TestUser alice = registerUser("alice.cardsec@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.cardsec@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Private Board");
        Long listId = createList(alice.token(), boardId, "Todo");
        Long cardId = createCard(alice.token(), listId, "Secret Card", "Private");

        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Injected\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hacked\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        Card unchanged = cardRepository.findById(cardId).orElseThrow();
        assertThat(unchanged.getTitle()).isEqualTo("Secret Card");
    }

    @Test
    void memberCanCreateGetUpdateAndDeleteCards() throws Exception {
        TestUser alice = registerUser("alice.cardmem@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.cardmem@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Team Board");
        Long listId = createList(alice.token(), boardId, "Todo");
        addMember(boardId, bob.userId(), BoardRole.MEMBER);

        Long cardId = createCard(bob.token(), listId, "Member Card", "Created by Bob");

        mockMvc.perform(get("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Member Card"));

        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateCardRequest("Member Card v2", "Edited"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Member Card v2"))
                .andExpect(jsonPath("$.description").value("Edited"));

        mockMvc.perform(delete("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isNoContent());

        assertThat(cardRepository.existsById(cardId)).isFalse();
    }

    @Test
    void createAndUpdateCardWithAssigneeAndDueDateIncludingPastDate() throws Exception {
        TestUser alice = registerUser("alice.assign@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.assign@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Assign Board");
        Long listId = createList(alice.token(), boardId, "Todo");
        addMember(boardId, bob.userId(), BoardRole.MEMBER);

        Instant futureDue = Instant.parse("2027-01-15T10:00:00Z");
        Instant pastDue = Instant.parse("2020-01-01T00:00:00Z");

        MvcResult created = mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateCardRequest("Assigned Task", "Desc", bob.userId(), futureDue)
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assigneeId").value(bob.userId()))
                .andExpect(jsonPath("$.dueDate").value(futureDue.toString()))
                .andReturn();

        Long cardId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Update with past dueDate -> allowed (200)
        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCardRequest("Overdue Task", "Still editable", alice.userId(), pastDue)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(alice.userId()))
                .andExpect(jsonPath("$.dueDate").value(pastDue.toString()));

        // Clear assigneeId and dueDate -> null
        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCardRequest("Unassigned Task", null, null, null)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").isEmpty())
                .andExpect(jsonPath("$.dueDate").isEmpty());
    }

    @Test
    void assignNonMemberOrInvalidDueDateReturns400() throws Exception {
        TestUser alice = registerUser("alice.assign400@example.com", "Alice Nguyen");
        TestUser outsider = registerUser("outsider.assign400@example.com", "Outsider");
        Long boardId = createBoard(alice.token(), "Assign Validation Board");
        Long listId = createList(alice.token(), boardId, "Todo");
        Long cardId = createCard(alice.token(), listId, "Existing Card", "Desc");

        // Create card with non-member assignee -> 400
        mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateCardRequest("Bad Assign", null, outsider.userId(), null)
                        )))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Update card with non-member assignee -> 400 and DB unchanged
        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCardRequest("Should Not Save", "Desc", outsider.userId(), null)
                        )))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        Card unchanged = cardRepository.findById(cardId).orElseThrow();
        assertThat(unchanged.getTitle()).isEqualTo("Existing Card");
        assertThat(unchanged.getAssignee()).isNull();

        // Invalid ISO-8601 dueDate -> 400
        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Bad Date\",\"dueDate\":\"not-a-date\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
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

    private Long createCard(String token, Long listId, String title, String description) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest(title, description))))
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
