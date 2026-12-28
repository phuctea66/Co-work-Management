# SPEC5A: Mốc 5A — Tính năng nhóm Backend (Thành viên bảng, Phân quyền, Giao việc & Hạn chót)

## 1. Mục tiêu và những việc KHÔNG làm

### Mục tiêu
- Xây dựng bộ API quản lý thành viên bảng (`board_members`) với phân quyền chặt ở tầng Service:
  - `GET /api/boards/{boardId}/members` — xem danh sách thành viên bảng (mọi thành viên `OWNER`/`MEMBER`).
  - `POST /api/boards/{boardId}/members` — mời thành viên mới vào bảng theo `email` (chỉ `OWNER`).
  - `PATCH /api/boards/{boardId}/members/{userId}` — đổi vai trò thành viên giữa `OWNER` và `MEMBER` (chỉ `OWNER`, chặn tự hạ quyền nếu là `OWNER` duy nhất).
  - `DELETE /api/boards/{boardId}/members/{userId}` — `OWNER` xóa thành viên khác, hoặc thành viên tự rời bảng (chặn xóa/rời nếu là `OWNER` duy nhất; tự động gỡ `assignee_id = null` trên mọi thẻ trong bảng đang giao cho người đó).
- Mở rộng API tạo và cập nhật thẻ (`POST /api/lists/{listId}/cards`, `PUT /api/cards/{cardId}`) để hỗ trợ gán/gỡ người phụ trách (`assigneeId`) và đặt/sửa/xóa hạn chót (`dueDate`), kiểm tra chặt `assigneeId` phải là thành viên của đúng bảng đó.
- Viết integration test đầy đủ cho 2 tài khoản cùng làm việc trên 1 bảng, phân quyền `OWNER`/`MEMBER`/người ngoài bảng, bảo vệ `OWNER` duy nhất, dọn `assignee_id` khi xóa thành viên và kiểm tra `assigneeId`/`dueDate` trên thẻ.

### KHÔNG làm trong mốc này
- KHÔNG sửa bất kỳ file nào trong `frontend/`, `docker-compose.yml` hay tạo `Dockerfile`/`README.md` (để sang Mốc 5B và 5C).
- KHÔNG tạo file migration Flyway mới và KHÔNG sửa `V1__init_schema.sql` (các cột `board_members.role`, `cards.assignee_id`, `cards.due_date` đã có sẵn từ Mốc 1; giữ nguyên `spring.jpa.hibernate.ddl-auto=validate`).
- KHÔNG sửa code trong package `auth/`, `user/`, `security/` hay `list/`.
- KHÔNG làm WebSocket, gửi email mời qua SMTP, thông báo hay lời mời chờ chấp nhận (bản v1 mời theo email tài khoản đã đăng ký sẽ thêm trực tiếp vào bảng).
- KHÔNG dùng `@Data` trên Entity, KHÔNG dùng `@Autowired` trên field, KHÔNG trả Entity trực tiếp ra API.

## 2. Danh sách file được tạo mới hoặc chỉnh sửa

Chỉ được phép thao tác trong danh sách dưới đây. Nếu cần thêm hoặc sửa file ngoài danh sách, **phải dừng lại và hỏi trước**.

### Tạo mới
- `backend/src/main/java/com/taskboard/common/exception/ConflictException.java` *(chỉ tạo mới nếu trong `common/exception/` chưa có exception `409 Conflict` dùng chung; nếu đã có thì tái sử dụng)*
- `backend/src/main/java/com/taskboard/board/BoardMemberService.java`
- `backend/src/main/java/com/taskboard/board/BoardMemberController.java`
- `backend/src/main/java/com/taskboard/board/dto/AddBoardMemberRequest.java`
- `backend/src/main/java/com/taskboard/board/dto/UpdateBoardMemberRoleRequest.java`
- `backend/src/main/java/com/taskboard/board/dto/BoardMemberResponse.java`
- `backend/src/test/java/com/taskboard/board/BoardMemberIntegrationTest.java`

### Chỉnh sửa
- `backend/src/main/java/com/taskboard/common/exception/GlobalExceptionHandler.java` *(bổ sung handler cho `ConflictException` -> `409` và `HttpMessageNotReadableException` -> `400` nếu chưa có)*
- `backend/src/main/java/com/taskboard/board/BoardMemberRepository.java`
- `backend/src/main/java/com/taskboard/card/CardRepository.java`
- `backend/src/main/java/com/taskboard/card/dto/CreateCardRequest.java`
- `backend/src/main/java/com/taskboard/card/dto/UpdateCardRequest.java`
- `backend/src/main/java/com/taskboard/card/CardService.java`
- `backend/src/test/java/com/taskboard/card/CardIntegrationTest.java`
- `.agent/rules/PROJECT.md` *(chỉ cập nhật ngắn gọn trạng thái hoàn thành Mốc 5A sau khi toàn bộ tiêu chí nghiệm thu đạt)*

## 3. Yêu cầu kỹ thuật và luồng xử lý

### 3.1. Xử lý lỗi bổ sung (`common/exception/`)
- Đảm bảo `GlobalExceptionHandler` trả đúng cấu trúc `ErrorResponse`:
  - `409 Conflict` cho trường hợp mời người dùng đã là thành viên của bảng (tái sử dụng exception `409` dùng chung hiện có hoặc tạo `ConflictException`).
  - `400 Bad Request` cho `HttpMessageNotReadableException` (ví dụ gửi `role` không thuộc enum `OWNER`/`MEMBER` hoặc `dueDate` sai định dạng ISO-8601).

### 3.2. Repository bổ sung (`board/` & `card/`)
- `BoardMemberRepository`: bổ sung:
  - `@Query("SELECT bm FROM BoardMember bm JOIN FETCH bm.user u WHERE bm.board.id = :boardId ORDER BY CASE WHEN bm.role = com.taskboard.board.BoardRole.OWNER THEN 0 ELSE 1 END, bm.joinedAt ASC, bm.id ASC") List<BoardMember> findAllByBoardIdWithUser(@Param("boardId") Long boardId)` *(tránh N+1 query và `LazyInitializationException` khi `open-in-view: false`; `OWNER` luôn đứng đầu)*
  - `boolean existsByBoardIdAndUserId(Long boardId, Long userId)`
  - `long countByBoardIdAndRole(Long boardId, BoardRole role)`
  - `List<BoardMember> findAllByBoardIdAndRole(Long boardId, BoardRole role)`
- `CardRepository`: bổ sung truy vấn dọn người phụ trách khi thành viên rời/bị xóa khỏi bảng (dùng subquery tường minh để an toàn với Hibernate 6 + PostgreSQL):
  - `@Modifying(clearAutomatically = true, flushAutomatically = true)`
  - `@Query("UPDATE Card c SET c.assignee = null WHERE c.assignee.id = :userId AND c.list.id IN (SELECT l.id FROM BoardList l WHERE l.board.id = :boardId)")`
  - `int clearAssigneeByBoardIdAndUserId(@Param("boardId") Long boardId, @Param("userId") Long userId)`

### 3.3. DTO & Quản lý thành viên bảng (`BoardMemberService`, `BoardMemberController`)
- Toàn bộ DTO dùng Java `record`:
  - `AddBoardMemberRequest`:
    - `@NotBlank(message = "Email không được để trống") @Email(message = "Email không hợp lệ") @Size(max = 255, message = "Email không được vượt quá 255 ký tự") String email`
    - `BoardRole role` *(tùy chọn; mặc định `BoardRole.MEMBER` nếu null)*
    - Compact constructor: nếu `email != null`, chuẩn hóa `email.trim().toLowerCase(Locale.ROOT)`.
  - `UpdateBoardMemberRoleRequest`:
    - `@NotNull(message = "Vai trò không được để trống") BoardRole role`
  - `BoardMemberResponse`:
    - `Long userId`, `String email`, `String fullName`, `BoardRole role`, `Instant joinedAt`
    - Kèm factory tĩnh `from(BoardMember member)`.
- Luồng xử lý `BoardMemberService` (`@RequiredArgsConstructor`):
  - **Xem danh sách (`getMembers(boardId, currentUserId)`, `@Transactional(readOnly = true)`):**
    - Gọi `boardAccessService.requireMember(boardId, currentUserId)`.
    - Trả danh sách từ `boardMemberRepository.findAllByBoardIdWithUser(boardId)` map sang `BoardMemberResponse`.
  - **Mời thành viên (`addMember(boardId, currentUserId, request)`, `@Transactional`):**
    - Gọi `boardAccessService.requireOwner(boardId, currentUserId)`.
    - Tìm user theo `userRepository.findByEmail(request.email())` -> không thấy ném `ResourceNotFoundException("Không tìm thấy người dùng với email này")`.
    - Kiểm tra `boardMemberRepository.existsByBoardIdAndUserId(boardId, targetUser.getId())` -> nếu đã tồn tại ném `409 Conflict` (`"Người dùng này đã là thành viên của bảng"`).
    - Tạo `BoardMember` với `board = boardRepository.getReferenceById(boardId)`, `user = targetUser`, `role = request.role() != null ? request.role() : BoardRole.MEMBER`, gọi `saveAndFlush` và trả `BoardMemberResponse`.
  - **Đổi vai trò (`updateMemberRole(boardId, targetUserId, currentUserId, request)`, `@Transactional`):**
    - Gọi `boardAccessService.requireOwner(boardId, currentUserId)`.
    - Tìm `targetMember = boardMemberRepository.findByBoardIdAndUserId(boardId, targetUserId)` -> không thấy ném `ResourceNotFoundException("Không tìm thấy thành viên trong bảng")`.
    - Nếu `targetMember.getRole() == BoardRole.OWNER && request.role() == BoardRole.MEMBER`:
      - Kiểm tra `boardMemberRepository.countByBoardIdAndRole(boardId, BoardRole.OWNER) <= 1` -> ném `BadRequestException("Bảng phải có ít nhất một chủ sở hữu (OWNER)")`.
      - Nếu `board.getOwner().getId().equals(targetUserId)`, chuyển `board.setOwner(...)` sang một `OWNER` khác trong bảng để `boards.owner_id` luôn nhất quán với danh sách `OWNER`.
    - Cập nhật `targetMember.setRole(request.role())`, `saveAndFlush` và trả `BoardMemberResponse`.
  - **Xóa thành viên / Tự rời bảng (`removeMember(boardId, targetUserId, currentUserId)`, `@Transactional`):**
    - Gọi `BoardMember actor = boardAccessService.requireMember(boardId, currentUserId)`.
    - Kiểm tra quyền: nếu `!currentUserId.equals(targetUserId) && actor.getRole() != BoardRole.OWNER` -> ném `ForbiddenException("Chỉ chủ sở hữu mới có quyền xóa thành viên khác")`.
    - Tìm `targetMember = boardMemberRepository.findByBoardIdAndUserId(boardId, targetUserId)` -> không thấy ném `ResourceNotFoundException("Không tìm thấy thành viên trong bảng")`.
    - Nếu `targetMember.getRole() == BoardRole.OWNER`:
      - Nếu `boardMemberRepository.countByBoardIdAndRole(boardId, BoardRole.OWNER) <= 1` -> ném `BadRequestException("Không thể xóa chủ sở hữu duy nhất của bảng")`.
      - Nếu `board.getOwner().getId().equals(targetUserId)`, chuyển `board.setOwner(...)` sang một `OWNER` khác và `boardRepository.saveAndFlush(board)`.
    - Xóa thành viên theo đúng thứ tự an toàn Persistence Context:
      1. `boardMemberRepository.delete(targetMember)` và `boardMemberRepository.flush()`.
      2. `cardRepository.clearAssigneeByBoardIdAndUserId(boardId, targetUserId)` (đảm bảo mọi thẻ trong bảng đang giao cho user này được đặt lại `assignee_id = null`).
- `BoardMemberController` (`/api/boards/{boardId}/members`):
  - `GET /api/boards/{boardId}/members` -> `200 OK` + `List<BoardMemberResponse>`.
  - `POST /api/boards/{boardId}/members` -> `201 Created` + `BoardMemberResponse`.
  - `PATCH /api/boards/{boardId}/members/{userId}` -> `200 OK` + `BoardMemberResponse`.
  - `DELETE /api/boards/{boardId}/members/{userId}` -> `204 No Content`.

### 3.4. Mở rộng Giao việc (`assigneeId`) & Hạn chót (`dueDate`) trên `Card`
- `CreateCardRequest` và `UpdateCardRequest` (Java `record`):
  - Bổ sung 2 trường tùy chọn: `Long assigneeId`, `Instant dueDate`.
  - **Không gắn `@Future`** lên `dueDate` (cho phép lưu/sửa tiêu đề hoặc mô tả trên thẻ đã quá hạn mà không bị chặn).
  - Bổ sung constructor phụ 2 tham số `(String title, String description)` gọi `this(title, description, null, null)` để không làm vỡ các test cũ ở Mốc 3B/3C.
- `CardService`:
  - Viết hàm nội bộ `resolveAssignee(Long boardId, Long assigneeId)`:
    - Nếu `assigneeId == null` -> trả `null` (chưa giao / gỡ người phụ trách).
    - Kiểm tra `boardMemberRepository.existsByBoardIdAndUserId(boardId, assigneeId)` -> nếu `false` ném `BadRequestException("Người được giao việc phải là thành viên của bảng")`.
    - Trả `userRepository.getReferenceById(assigneeId)`.
  - Trong `createCard`: gán `card.setAssignee(resolveAssignee(boardId, request.assigneeId()))` và `card.setDueDate(request.dueDate())`.
  - Trong `updateCard`: cập nhật `card.setAssignee(resolveAssignee(boardId, request.assigneeId()))` và `card.setDueDate(request.dueDate())` cùng `title`, `description`, dùng `saveAndFlush`.
- `CardResponse`: giữ nguyên các trường `assigneeId` và `dueDate` hiện có (không truy cập trường lazy `assignee.fullName` trong `CardResponse` để bảo toàn cơ chế 2 query không N+1 ở `GET /api/boards/{boardId}/lists` và giữ tương thích 100% với 52 test cũ).

### 3.5. Trường hợp lỗi bắt buộc xử lý đúng
- **Chưa đăng nhập:** `401 Unauthorized`.
- **Người ngoài bảng gọi bất kỳ API `/api/boards/{boardId}/members/**` nào:** `403 Forbidden`.
- **Thành viên `MEMBER` gọi mời thành viên, đổi vai trò hoặc xóa thành viên khác:** `403 Forbidden`.
- **Mời email không tồn tại trong hệ thống:** `404 Not Found`.
- **Mời người đã là thành viên của bảng:** `409 Conflict`.
- **Hạ quyền hoặc xóa `OWNER` duy nhất của bảng:** `400 Bad Request`.
- **Giao thẻ (`assigneeId`) cho user không tồn tại hoặc không phải thành viên của bảng:** `400 Bad Request`, không làm thay đổi DB.
- **Gửi `role` sai enum hoặc `dueDate` sai định dạng ISO-8601:** `400 Bad Request` đúng chuẩn `ErrorResponse`.

## 4. Tiêu chí nghiệm thu & Lệnh kiểm tra

1. **Build và toàn bộ test tự động pass (giữ nguyên toàn bộ 52 test cũ + bộ test mới):**
   - Lệnh: `docker compose up -d && cd backend && ./mvnw test` (Windows: `mvnw.cmd test`)
   - Đạt khi: `BUILD SUCCESS`, pass 52 test cũ cùng toàn bộ test mới trong `BoardMemberIntegrationTest` và các test bổ sung trong `CardIntegrationTest`, phủ đủ các kịch bản:
     - `401` khi chưa đăng nhập; `403` khi người ngoài bảng thao tác; `404` khi `boardId` hoặc `userId` thành viên không tồn tại.
     - `OWNER` mời `userB` theo email (cả email có chữ hoa/khoảng trắng) -> `201 Created`, vai trò mặc định `MEMBER`; `userB` gọi `GET /api/boards` thấy bảng, gọi `GET /api/boards/{boardId}/members` thấy cả 2 thành viên (`OWNER` đứng trước), và tạo/sửa/kéo thả thẻ được trên bảng đó.
     - Mời email không tồn tại -> `404`; mời trùng thành viên -> `409`; `MEMBER` mời/đổi quyền/xóa người khác -> `403`.
     - Đổi vai trò `userB` lên `OWNER` -> `200`; hạ quyền `userB` về `MEMBER` -> `200`; chặn hạ quyền hoặc xóa khi chỉ còn 1 `OWNER` -> `400`.
     - Chuyển `userB` thành `OWNER` rồi xóa/tự rời `userA` (chủ cũ) -> `204`, đồng thời `board.ownerId` được chuyển sang `userB` và `userA` mất quyền truy cập bảng (`403`).
     - Gán `assigneeId` (là thành viên bảng) và `dueDate` (kể cả ngày quá khứ) khi tạo và sửa thẻ -> `200`/`201`, lưu bền vững; gỡ `assigneeId = null` và `dueDate = null` -> `200`; giao cho user ngoài bảng -> `400`; `dueDate` sai định dạng -> `400`.
     - Khi xóa thành viên `userB` (hoặc `userB` tự rời bảng) -> toàn bộ thẻ trong bảng đang giao cho `userB` tự động có `assigneeId = null`, còn thẻ ở bảng khác (nếu `userB` cũng tham gia) không bị ảnh hưởng.
2. **Kiểm tra khởi động app & xác minh thực tế 2 tài khoản bằng `curl`:**
   - Lệnh: `cd backend && ./mvnw spring-boot:run`
   - Xác minh Hibernate `validate` pass không lỗi.
   - Chạy kịch bản `curl` với 2 tài khoản `owner` và `member`: `owner` tạo bảng -> mời `member` -> `member` xem bảng & danh sách thành viên -> `owner` giao thẻ kèm `dueDate` cho `member` -> `member` đọc lại thẻ thấy đúng `assigneeId` & `dueDate` -> `owner` xóa `member` -> xác minh thẻ tự về `assigneeId: null` và `member` bị `403` khi truy cập lại bảng.
3. **Dọn dữ liệu test thủ công & kiểm tra phạm vi:**
   - Xóa dữ liệu test thủ công khỏi PostgreSQL (nếu tạo ngoài test tự động).
   - Kiểm tra `git status`: chỉ có đúng các file trong mục 2; không sửa `frontend/`, `V1__init_schema.sql`, `docker-compose.yml`; `ddl-auto` giữ `validate`; `.agent/rules/PROJECT.md` được cập nhật ngắn gọn trạng thái Mốc 5A.
