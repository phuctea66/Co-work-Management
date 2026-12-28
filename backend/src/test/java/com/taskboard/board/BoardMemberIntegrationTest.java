package com.taskboard.board;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.taskboard.auth.dto.RegisterRequest;
import com.taskboard.board.dto.AddBoardMemberRequest;
import com.taskboard.board.dto.CreateBoardRequest;
import com.taskboard.board.dto.UpdateBoardMemberRoleRequest;
import com.taskboard.card.Card;
import com.taskboard.card.CardRepository;
import com.taskboard.card.dto.CreateCardRequest;
import com.taskboard.card.dto.MoveCardRequest;
import com.taskboard.card.dto.UpdateCardRequest;
import com.taskboard.list.dto.CreateListRequest;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class BoardMemberIntegrationTest {

    private final MockMvc mockMvc;
    private final ObjectMapper objectMapper;
    private final BoardRepository boardRepository;
    private final CardRepository cardRepository;

    BoardMemberIntegrationTest(
            MockMvc mockMvc,
            ObjectMapper objectMapper,
            BoardRepository boardRepository,
            CardRepository cardRepository
    ) {
        this.mockMvc = mockMvc;
        this.objectMapper = objectMapper;
        this.boardRepository = boardRepository;
        this.cardRepository = cardRepository;
    }

    @Test
    void memberEndpointsWithoutTokenReturn401() throws Exception {
        mockMvc.perform(get("/api/boards/1/members"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/api/boards/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@example.com\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/boards/1/members/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/boards/1/members/2"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void outsiderForbiddenAndMissingBoardOrMemberNotFound() throws Exception {
        TestUser owner = registerUser("owner.sec@example.com", "Owner A");
        TestUser outsider = registerUser("outsider.sec@example.com", "Outsider B");
        Long boardId = createBoard(owner.token(), "Private Board");

        mockMvc.perform(get("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(outsider.token())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(outsider.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddBoardMemberRequest(outsider.email(), null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/boards/999999/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(patch("/api/boards/" + boardId + "/members/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.OWNER))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/api/boards/" + boardId + "/members/999999")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void ownerInvitesMemberByEmailAndMemberCollaboratesOnBoard() throws Exception {
        TestUser owner = registerUser("owner.collab@example.com", "Owner A");
        TestUser member = registerUser("member.collab@example.com", "Member B");
        Long boardId = createBoard(owner.token(), "Team Board");
        Long todoListId = createList(owner.token(), boardId, "Todo");
        Long doingListId = createList(owner.token(), boardId, "Doing");

        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"  MEMBER.COLLAB@EXAMPLE.COM  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").value(member.userId()))
                .andExpect(jsonPath("$.email").value("member.collab@example.com"))
                .andExpect(jsonPath("$.fullName").value("Member B"))
                .andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.joinedAt").exists());

        // Member sees board in GET /api/boards
        mockMvc.perform(get("/api/boards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(boardId))
                .andExpect(jsonPath("$[0].myRole").value("MEMBER"));

        // Member lists members: OWNER appears first
        mockMvc.perform(get("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].userId").value(owner.userId()))
                .andExpect(jsonPath("$[0].role").value("OWNER"))
                .andExpect(jsonPath("$[1].userId").value(member.userId()))
                .andExpect(jsonPath("$[1].role").value("MEMBER"));

        // Member creates, updates, and moves card on board
        Long cardId = createCard(member.token(), todoListId, "Member Task", null, null);

        mockMvc.perform(put("/api/cards/" + cardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCardRequest("Member Task Edited", "Details", member.userId(), null)
                        )))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Member Task Edited"))
                .andExpect(jsonPath("$.assigneeId").value(member.userId()));

        mockMvc.perform(patch("/api/cards/" + cardId + "/move")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new MoveCardRequest(doingListId, 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.listId").value(doingListId))
                .andExpect(jsonPath("$.position").value(1000));
    }

    @Test
    void inviteErrorsAndMemberRoleRestrictions() throws Exception {
        TestUser owner = registerUser("owner.err@example.com", "Owner A");
        TestUser member = registerUser("member.err@example.com", "Member B");
        TestUser third = registerUser("third.err@example.com", "User C");
        Long boardId = createBoard(owner.token(), "Rules Board");

        // Unknown email -> 404
        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.com\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Invalid enum role -> 400
        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"member.err@example.com\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Add member once -> 201
        addMember(owner.token(), boardId, member.email(), BoardRole.MEMBER);

        // Duplicate invite -> 409
        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddBoardMemberRequest(member.email(), null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // MEMBER cannot invite, change roles, or remove others -> 403
        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddBoardMemberRequest(third.email(), null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/boards/" + boardId + "/members/" + owner.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.MEMBER))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/boards/" + boardId + "/members/" + owner.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void soleOwnerProtectionRoleChangeAndOwnerTransferSyncsBoardOwnerId() throws Exception {
        TestUser ownerA = registerUser("ownera.role@example.com", "Owner A");
        TestUser userB = registerUser("userb.role@example.com", "User B");
        Long boardId = createBoard(ownerA.token(), "Ownership Board");

        // Sole OWNER cannot demote self -> 400
        mockMvc.perform(patch("/api/boards/" + boardId + "/members/" + ownerA.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.MEMBER))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        // Sole OWNER cannot remove self -> 400
        mockMvc.perform(delete("/api/boards/" + boardId + "/members/" + ownerA.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        addMember(ownerA.token(), boardId, userB.email(), BoardRole.MEMBER);

        // Promote userB to OWNER -> 200
        mockMvc.perform(patch("/api/boards/" + boardId + "/members/" + userB.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.OWNER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("OWNER"));

        // Demote userB back to MEMBER -> 200
        mockMvc.perform(patch("/api/boards/" + boardId + "/members/" + userB.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.MEMBER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MEMBER"));

        // Promote userB to OWNER again, then ownerA leaves board -> 204 & board.ownerId synced to userB
        mockMvc.perform(patch("/api/boards/" + boardId + "/members/" + userB.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateBoardMemberRoleRequest(BoardRole.OWNER))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/boards/" + boardId + "/members/" + ownerA.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token())))
                .andExpect(status().isNoContent());

        Board updatedBoard = boardRepository.findById(boardId).orElseThrow();
        assertThat(updatedBoard.getOwner().getId()).isEqualTo(userB.userId());

        // ownerA loses access -> 403
        mockMvc.perform(get("/api/boards/" + boardId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerA.token())))
                .andExpect(status().isForbidden());
    }

    @Test
    void removingOrLeavingMemberClearsAssigneeOnlyInTargetBoard() throws Exception {
        TestUser owner = registerUser("owner.clean@example.com", "Owner A");
        TestUser member = registerUser("member.clean@example.com", "Member B");

        Long board1Id = createBoard(owner.token(), "Board 1");
        Long list1Id = createList(owner.token(), board1Id, "Todo 1");
        addMember(owner.token(), board1Id, member.email(), BoardRole.MEMBER);
        Long cardInBoard1 = createCard(owner.token(), list1Id, "Task in Board 1", member.userId(), null);

        Long board2Id = createBoard(owner.token(), "Board 2");
        Long list2Id = createList(owner.token(), board2Id, "Todo 2");
        addMember(owner.token(), board2Id, member.email(), BoardRole.MEMBER);
        Long cardInBoard2 = createCard(owner.token(), list2Id, "Task in Board 2", member.userId(), null);

        // Owner removes member from Board 1 -> clears assignee on Board 1 only
        mockMvc.perform(delete("/api/boards/" + board1Id + "/members/" + member.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner.token())))
                .andExpect(status().isNoContent());

        Card board1CardAfter = cardRepository.findById(cardInBoard1).orElseThrow();
        Card board2CardAfter = cardRepository.findById(cardInBoard2).orElseThrow();
        assertThat(board1CardAfter.getAssignee()).isNull();
        assertThat(board2CardAfter.getAssignee()).isNotNull();
        assertThat(board2CardAfter.getAssignee().getId()).isEqualTo(member.userId());

        // Member leaves Board 2 themselves -> 204 & clears assignee on Board 2
        mockMvc.perform(delete("/api/boards/" + board2Id + "/members/" + member.userId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(member.token())))
                .andExpect(status().isNoContent());

        Card board2CardAfterLeave = cardRepository.findById(cardInBoard2).orElseThrow();
        assertThat(board2CardAfterLeave.getAssignee()).isNull();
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
                json.get("user").get("email").asText(),
                json.get("accessToken").asText()
        );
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

    private Long createCard(String token, Long listId, String title, Long assigneeId, java.time.Instant dueDate)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/lists/" + listId + "/cards")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateCardRequest(title, null, assigneeId, dueDate))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void addMember(String ownerToken, Long boardId, String email, BoardRole role) throws Exception {
        mockMvc.perform(post("/api/boards/" + boardId + "/members")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddBoardMemberRequest(email, role))))
                .andExpect(status().isCreated());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestUser(Long userId, String email, String token) {
    }
}
