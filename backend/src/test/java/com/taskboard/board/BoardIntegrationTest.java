package com.taskboard.board;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskboard.auth.dto.RegisterRequest;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.board.dto.UpdateBoardRequest;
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
class BoardIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final BoardRepository boardRepository;
    private final BoardMemberRepository boardMemberRepository;
    private final UserRepository userRepository;

    BoardIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            BoardRepository boardRepository,
            BoardMemberRepository boardMemberRepository,
            UserRepository userRepository
    ) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.boardRepository = boardRepository;
        this.boardMemberRepository = boardMemberRepository;
        this.userRepository = userRepository;
    }

    @Test
    void boardsEndpointsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(get("/api/boards"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        mockMvc.perform(post("/api/boards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Sprint 1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void createBoardAssignsOwnerAndNormalizesFields() throws Exception {
        TestUser alice = registerUser("alice.board@example.com", "Alice Nguyen");

        MvcResult result = mockMvc.perform(post("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"  Sprint 1  \",\"description\":\"   \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Sprint 1"))
                .andExpect(jsonPath("$.description").isEmpty())
                .andExpect(jsonPath("$.ownerId").value(alice.userId()))
                .andExpect(jsonPath("$.myRole").value("OWNER"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andReturn();

        Long boardId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        BoardMember member = boardMemberRepository.findByBoardIdAndUserId(boardId, alice.userId()).orElseThrow();
        assertThat(member.getRole()).isEqualTo(BoardRole.OWNER);
    }

    @Test
    void createBoardInvalidTitleReturns400WithFieldError() throws Exception {
        TestUser alice = registerUser("alice.invalid@example.com", "Alice Nguyen");

        mockMvc.perform(post("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \",\"description\":\"desc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors.title").exists());

        String tooLongTitle = "a".repeat(151);
        mockMvc.perform(post("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBoardRequest(tooLongTitle, null))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.title").exists());
    }

    @Test
    void invalidBoardIdTypeReturns400() throws Exception {
        TestUser alice = registerUser("alice.type@example.com", "Alice Nguyen");

        mockMvc.perform(get("/api/boards/abc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors").isMap());
    }

    @Test
    void nonExistentBoardReturns404() throws Exception {
        TestUser alice = registerUser("alice.notfound@example.com", "Alice Nguyen");

        mockMvc.perform(get("/api/boards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        mockMvc.perform(put("/api/boards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardRequest("Updated", null))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/boards/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getMyBoardsIsolatesDataBetweenUsers() throws Exception {
        TestUser alice = registerUser("alice.list@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.list@example.com", "Bob Tran");

        Long aliceBoardId = createBoard(alice.token(), "Alice Board", "Private board");

        mockMvc.perform(get("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(aliceBoardId))
                .andExpect(jsonPath("$[0].myRole").value("OWNER"));

        mockMvc.perform(get("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nonMemberCannotGetUpdateOrDeleteBoard() throws Exception {
        TestUser alice = registerUser("alice.owner@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.outsider@example.com", "Bob Tran");

        Long boardId = createBoard(alice.token(), "Secret Board", "Initial desc");

        mockMvc.perform(get("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.fieldErrors").isMap());

        mockMvc.perform(put("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardRequest("Hacked", "Hacked"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(delete("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        Board unchanged = boardRepository.findById(boardId).orElseThrow();
        assertThat(unchanged.getTitle()).isEqualTo("Secret Board");
        assertThat(unchanged.getDescription()).isEqualTo("Initial desc");
    }

    @Test
    void memberCanGetAndUpdateBoardButCannotDelete() throws Exception {
        TestUser alice = registerUser("alice.team@example.com", "Alice Nguyen");
        TestUser bob = registerUser("bob.member@example.com", "Bob Tran");

        Long boardId = createBoard(alice.token(), "Team Board", "Initial");

        Board board = boardRepository.findById(boardId).orElseThrow();
        User bobUser = userRepository.findById(bob.userId()).orElseThrow();
        BoardMember bobMember = new BoardMember();
        bobMember.setBoard(board);
        bobMember.setUser(bobUser);
        bobMember.setRole(BoardRole.MEMBER);
        boardMemberRepository.saveAndFlush(bobMember);

        mockMvc.perform(get("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(boardId))
                .andExpect(jsonPath("$.myRole").value("MEMBER"));

        mockMvc.perform(put("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardRequest("Team Board Updated", "Edited by Bob"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Team Board Updated"))
                .andExpect(jsonPath("$.description").value("Edited by Bob"))
                .andExpect(jsonPath("$.myRole").value("MEMBER"));

        mockMvc.perform(delete("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        assertThat(boardRepository.existsById(boardId)).isTrue();
    }

    @Test
    void ownerCanUpdateAndDeleteBoardAndCleansMembers() throws Exception {
        TestUser alice = registerUser("alice.crud@example.com", "Alice Nguyen");
        Long boardId = createBoard(alice.token(), "Old Title", "Old Desc");

        mockMvc.perform(put("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardRequest("  New Title  ", "  New Desc  "))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New Title"))
                .andExpect(jsonPath("$.description").value("New Desc"))
                .andExpect(jsonPath("$.myRole").value("OWNER"));

        mockMvc.perform(delete("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNoContent());

        assertThat(boardRepository.existsById(boardId)).isFalse();
        assertThat(boardMemberRepository.findByBoardIdAndUserId(boardId, alice.userId())).isEmpty();

        mockMvc.perform(get("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private TestUser registerUser(String email, String fullName) throws Exception {
        RegisterRequest request = new RegisterRequest(email, "Password123", fullName);
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new TestUser(
                json.get("user").get("id").asLong(),
                json.get("accessToken").asText()
        );
    }

    private Long createBoard(String token, String title, String description) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateBoardRequest(title, description))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestUser(Long userId, String token) {
    }
}
