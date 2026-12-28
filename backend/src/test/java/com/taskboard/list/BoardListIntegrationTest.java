package com.taskboard.list;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskboard.auth.dto.RegisterRequest;
import com.taskboard.board.Board;
import com.taskboard.board.BoardMember;
import com.taskboard.board.BoardMemberRepository;
import com.taskboard.board.BoardRepository;
import com.taskboard.board.BoardRole;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.card.CardRepository;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.list.dto.CreateListRequest;
import com.taskboard.list.dto.UpdateListRequest;
import com.taskboard.user.User;
import com.taskboard.user.UserRepository;
import jakarta.persistence.EntityManager;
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
class BoardListIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final BoardListRepository boardListRepository;
    private final CardRepository cardRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;

    BoardListIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            BoardRepository boardRepository,
            BoardMemberRepository boardMemberRepository,
            BoardListRepository boardListRepository,
            CardRepository cardRepository,
            UserRepository userRepository,
            EntityManager entityManager
    ) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.boardRepository = boardRepository;
        this.boardMemberRepository = boardMemberRepository;
        this.boardListRepository = boardListRepository;
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }

    @Test
    void listEndpointsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(get("/api/boards/1/lists"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        mockMvc.perform(post("/api/boards/1/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Todo\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/lists/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/lists/1"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void emptyBoardReturnsEmptyListsArray() throws Exception {
        TestUser alice = registerUser("alice.emptylist@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Empty Board");

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void createThreeListsAssignsPositions1000StepAndReturnsOrderedKanban() throws Exception {
        TestUser alice = registerUser("alice.kanban@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Kanban Board");

        MvcResult first = mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  Todo  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.boardId").value(boardId))
                .andExpect(jsonPath("$.title").value("Todo"))
                .andExpect(jsonPath("$.position").value(1000))
                .andReturn();

        Long todoListId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateListRequest("Doing"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(2000));

        mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateListRequest("Done"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.position").value(3000));

        createCard(alice.token(), todoListId, "Task 1", "First task");
        createCard(alice.token(), todoListId, "Task 2", "Second task");

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Todo"))
                .andExpect(jsonPath("$[0].position").value(1000))
                .andExpect(jsonPath("$[0].cards.length()").value(2))
                .andExpect(jsonPath("$[0].cards[0].title").value("Task 1"))
                .andExpect(jsonPath("$[0].cards[0].position").value(1000))
                .andExpect(jsonPath("$[0].cards[1].title").value("Task 2"))
                .andExpect(jsonPath("$[0].cards[1].position").value(2000))
                .andExpect(jsonPath("$[1].title").value("Doing"))
                .andExpect(jsonPath("$[1].cards.length()").value(0))
                .andExpect(jsonPath("$[2].title").value("Done"))
                .andExpect(jsonPath("$[2].cards.length()").value(0));
    }

    @Test
    void invalidInputAndTypeMismatchReturn400() throws Exception {
        TestUser alice = registerUser("alice.list400@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Validation Board");

        mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        String tooLong = "x".repeat(151);
        mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateListRequest(tooLong))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        mockMvc.perform(get("/api/boards/abc/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(put("/api/lists/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Valid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nonExistentBoardOrListReturns404() throws Exception {
        TestUser alice = registerUser("alice.list404@example.com", "Alice Nguyen");

        mockMvc.perform(get("/api/boards/999999/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(post("/api/boards/999999/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Todo\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(put("/api/lists/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Updated\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/lists/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void nonMemberIsForbiddenOnAllListOperations() throws Exception {
        TestUser alice = registerUser("alice.listsec@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.listsec@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Private Board");
        Long listId = createList(alice.token(), boardId, "Backlog");

        mockMvc.perform(get("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Unauthorized List\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(put("/api/lists/" + listId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hacked\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/lists/" + listId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        BoardList unchanged = boardListRepository.findById(listId).orElseThrow();
        assertThat(unchanged.getTitle()).isEqualTo("Backlog");
    }

    @Test
    void memberCanCreateUpdateAndDeleteLists() throws Exception {
        TestUser alice = registerUser("alice.listmem@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.listmem@example.com", "Bob Tran");
        Long boardId = createBoard(alice.token(), "Shared Board");
        addMember(boardId, bob.userId(), BoardRole.MEMBER);

        MvcResult created = mockMvc.perform(post("/api/boards/" + boardId + "/lists")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateListRequest("In Review"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("In Review"))
                .andExpect(jsonPath("$.position").value(1000))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(created.getResponse().getContentAsString());
        Long listId = createdJson.get("id").asLong();
        Instant initialUpdatedAt = Instant.parse(createdJson.get("updatedAt").asText());

        MvcResult updated = mockMvc.perform(put("/api/lists/" + listId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateListRequest("  QA Review  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("QA Review"))
                .andReturn();

        Instant newUpdatedAt = Instant.parse(
                objectMapper.readTree(updated.getResponse().getContentAsString()).get("updatedAt").asText()
        );
        assertThat(newUpdatedAt).isAfterOrEqualTo(initialUpdatedAt);

        mockMvc.perform(delete("/api/lists/" + listId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isNoContent());

        assertThat(boardListRepository.existsById(listId)).isFalse();
    }

    @Test
    void deleteListRemovesChildCardsAndDeleteBoardCascadesListsAndCards() throws Exception {
        TestUser alice = registerUser("alice.cascade@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Cascade Board");
        Long list1Id = createList(alice.token(), boardId, "List 1");
        Long list2Id = createList(alice.token(), boardId, "List 2");
        Long card1Id = createCard(alice.token(), list1Id, "Card 1", "In list 1");
        Long card2Id = createCard(alice.token(), list2Id, "Card 2", "In list 2");

        mockMvc.perform(delete("/api/lists/" + list1Id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNoContent());

        assertThat(boardListRepository.existsById(list1Id)).isFalse();
        assertThat(cardRepository.existsById(card1Id)).isFalse();
        assertThat(boardListRepository.existsById(list2Id)).isTrue();
        assertThat(cardRepository.existsById(card2Id)).isTrue();

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(delete("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        assertThat(boardRepository.existsById(boardId)).isFalse();
        assertThat(boardListRepository.existsById(list2Id)).isFalse();
        assertThat(cardRepository.existsById(card2Id)).isFalse();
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
